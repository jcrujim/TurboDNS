package com.turbodns.app.shizuku;

interface IPrivilegedHelper {
    boolean grantWriteSecureSettings(String packageName);
    void destroy();
}
