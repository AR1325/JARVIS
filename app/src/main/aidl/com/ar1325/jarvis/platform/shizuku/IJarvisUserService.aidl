package com.ar1325.jarvis.platform.shizuku;

/**
 * Narrow Binder contract for the optional Shizuku UserService.
 * Only explicit, typed methods belong here. Never expose generic shell execution.
 */
interface IJarvisUserService {
    void destroy() = 16777114;
    void exit() = 1;
    String getRuntimeInfo() = 2;
    String setWifiEnabled(boolean enabled) = 3;
}
