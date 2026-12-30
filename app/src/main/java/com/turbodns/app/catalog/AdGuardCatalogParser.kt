package com.turbodns.app.catalog

import com.turbodns.app.data.AppSettingsRepository
import com.turbodns.app.data.DnsAccent
import com.turbodns.app.data.DnsValidator
import org.json.JSONArray
import org.json.JSONObject

object AdGuardCatalogParser {

    private val LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val TLS_BACKTICK_REGEX = Regex("`tls://([^`\\s]+)`", RegexOption.IGNORE_CASE)
    private val HOSTNAME_BACKTICK_REGEX = Regex("hostname:\\s*`([^`\\s]+)`", RegexOption.IGNORE_CASE)
    private val ANY_BACKTICK_REGEX = Regex("`([^`\\s]+)`")
    private val PROVIDER_INLINE_REGEX = Regex("provider:\\s*`([^`]+)`", RegexOption.IGNORE_CASE)
    private val IP_HINT_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?$")

    fun parse(
        rawContent: String,
        referenceBaseUrl: String = AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL
    ): List<CatalogDnsEntry> {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()
        return if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            parseJson(trimmed, referenceBaseUrl)
        } else {
            parseMarkdown(trimmed, referenceBaseUrl)
        }
    }

    private fun parseJson(
        jsonText: String,
        referenceBaseUrl: String
    ): List<CatalogDnsEntry> {
        val array = if (jsonText.startsWith("[")) {
            JSONArray(jsonText)
        } else {
            val root = JSONObject(jsonText)
            root.optJSONArray("entries")
                ?: root.optJSONArray("profiles")
                ?: JSONArray()
        }

        val seenHosts = mutableSetOf<String>()
        val results = mutableListOf<CatalogDnsEntry>()

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val rawHost = obj.optString("hostname", obj.optString("primaryDns", ""))
            val normalizedHost = DnsValidator.normalizeHostname(rawHost)
            if (!DnsValidator.isValidDotHostname(normalizedHost)) continue
            if (!seenHosts.add(normalizedHost)) continue

            val provider = obj.optString("provider", obj.optString("name", normalizedHost)).trim()
                .ifEmpty { normalizedHost }
            val variant = obj.optString("variant", "").trim()
            val rawDesc = obj.optString("sourceDescription", obj.optString("description", "")).trim()
            val tier = CatalogTier.fromName(obj.optString("tier", CatalogTier.GLOBAL.name))
            val refUrl = obj.optString("referenceUrl", "").ifBlank {
                "$referenceBaseUrl#${slugify(provider)}"
            }

            val classified = DnsCatalogClassifier.classify(
                provider = provider,
                variant = variant,
                hostname = normalizedHost,
                tier = tier,
                rawDescription = rawDesc,
                referenceUrl = refUrl,
                displayNameOverride = obj.optString("displayName", obj.optString("name", ""))
                    .takeIf { it.isNotBlank() }
            )

            val spanishOverride = obj.optString("spanishSummary", "").takeIf { it.isNotBlank() }
            val accentOverride = obj.optString("accent", "").takeIf { it.isNotBlank() }?.let { DnsAccent.fromName(it) }
            val tagOverride = obj.optString("tag", "").takeIf { it.isNotBlank() }

            results.add(
                classified.copy(
                    spanishSummary = spanishOverride ?: classified.spanishSummary,
                    suggestedAccent = accentOverride ?: classified.suggestedAccent,
                    suggestedTag = tagOverride ?: classified.suggestedTag
                )
            )
        }
        return results
    }

    private fun parseMarkdown(
        markdown: String,
        referenceBaseUrl: String
    ): List<CatalogDnsEntry> {
        var currentTier = CatalogTier.GLOBAL
        var currentProvider = ""
        var currentVariant = ""
        val providerDesc = StringBuilder()
        val variantDesc = StringBuilder()
        var inAdmonition = false

        val seenHosts = mutableSetOf<String>()
        val results = mutableListOf<CatalogDnsEntry>()

        for (line in markdown.lineSequence()) {
            val trimmed = line.trim()

            if (trimmed.startsWith(":::")) {
                inAdmonition = !inAdmonition
                continue
            }

            when {
                trimmed.startsWith("## ") -> {
                    val heading = cleanMarkdownText(trimmed.removePrefix("## ")).lowercase()
                    currentTier = when {
                        heading.contains("regional") -> CatalogTier.REGIONAL
                        heading.contains("personal") || heading.contains("small") -> CatalogTier.PERSONAL
                        else -> CatalogTier.GLOBAL
                    }
                    currentProvider = ""
                    currentVariant = ""
                    providerDesc.clear()
                    variantDesc.clear()
                    inAdmonition = false
                }

                trimmed.startsWith("### ") -> {
                    currentProvider = cleanMarkdownText(trimmed.removePrefix("### "))
                    currentVariant = ""
                    providerDesc.clear()
                    variantDesc.clear()
                    inAdmonition = false
                }

                trimmed.startsWith("#### ") -> {
                    currentVariant = cleanMarkdownText(trimmed.removePrefix("#### "))
                    variantDesc.clear()
                    inAdmonition = false
                }

                trimmed.startsWith("|") && currentProvider.isNotEmpty() -> {
                    val cols = trimmed.split("|").map { it.trim() }
                    if (cols.size < 3) continue
                    val protocolCol = cols[1].lowercase()
                    if (!protocolCol.contains("dns-over-tls") && !protocolCol.contains("dns mediante tls")) {
                        continue
                    }

                    val addressCol = cols[2]
                    val rawCandidate = extractHostnameCandidate(addressCol) ?: continue
                    val normalizedHost = DnsValidator.normalizeHostname(rawCandidate)
                    if (!DnsValidator.isValidDotHostname(normalizedHost)) continue
                    if (!seenHosts.add(normalizedHost)) continue

                    val inlineProvider = PROVIDER_INLINE_REGEX.find(addressCol)?.groupValues?.get(1)?.trim()
                    val displayOverride = if (!inlineProvider.isNullOrBlank()) {
                        val cleanInline = cleanMarkdownText(inlineProvider)
                        if (currentProvider.equals("DNS Privacy", ignoreCase = true) ||
                            !cleanInline.equals(currentProvider, ignoreCase = true)
                        ) {
                            cleanInline
                        } else {
                            null
                        }
                    } else {
                        null
                    }

                    val desc = listOf(variantDesc.toString().trim(), providerDesc.toString().trim())
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                        .take(500)

                    val cleanBaseRef = referenceBaseUrl.substringBefore("#")
                    val refUrl = "$cleanBaseRef#${slugify(currentProvider)}"

                    results.add(
                        DnsCatalogClassifier.classify(
                            provider = currentProvider,
                            variant = currentVariant,
                            hostname = normalizedHost,
                            tier = currentTier,
                            rawDescription = desc,
                            referenceUrl = refUrl,
                            displayNameOverride = displayOverride
                        )
                    )
                }

                !inAdmonition &&
                    currentProvider.isNotEmpty() &&
                    trimmed.isNotEmpty() &&
                    !trimmed.startsWith("#") &&
                    !trimmed.startsWith("---") &&
                    !trimmed.startsWith("<!--") &&
                    !trimmed.startsWith("<") -> {
                    val cleanProse = cleanMarkdownText(trimmed)
                    if (cleanProse.isNotEmpty() && !cleanProse.lowercase().startsWith("note:")) {
                        val target = if (currentVariant.isEmpty()) providerDesc else variantDesc
                        if (target.length < 400) {
                            if (target.isNotEmpty()) target.append(' ')
                            target.append(cleanProse)
                        }
                    }
                }
            }
        }

        return results
    }

    private fun extractHostnameCandidate(addressCol: String): String? {
        TLS_BACKTICK_REGEX.find(addressCol)?.let { return it.groupValues[1] }
        HOSTNAME_BACKTICK_REGEX.find(addressCol)?.let { return it.groupValues[1] }
        for (match in ANY_BACKTICK_REGEX.findAll(addressCol)) {
            val token = match.groupValues[1].trim()
            if (token.isEmpty()) continue
            if (token.contains("://") && !token.lowercase().startsWith("tls://")) continue
            if (IP_HINT_REGEX.matches(token) || token.contains("::") || token.startsWith("[")) continue
            val before = addressCol.substring(0, match.range.first).trimEnd().lowercase()
            if (before.endsWith("provider:") || before.endsWith("proveedor:")) continue
            return token
        }
        return null
    }

    private fun cleanMarkdownText(raw: String): String {
        return raw
            .replace(LINK_REGEX, "$1")
            .replace("**", "")
            .replace("__", "")
            .replace("*", "")
            .replace("`", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun slugify(text: String): String {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
    }
}
