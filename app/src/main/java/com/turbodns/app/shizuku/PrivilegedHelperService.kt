package com.turbodns.app.shizuku

import kotlin.system.exitProcess

class PrivilegedHelperService : IPrivilegedHelper.Stub() {

    override fun grantWriteSecureSettings(packageName: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(
                arrayOf("pm", "grant", packageName, "android.permission.WRITE_SECURE_SETTINGS")
            )
            process.waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
