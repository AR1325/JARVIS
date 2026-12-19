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
    String setScreenBrightness(int percent) = 4;
    String setBatterySaverEnabled(boolean enabled) = 5;
    String setAutoRotateEnabled(boolean enabled) = 6;
    String setAutoBrightnessEnabled(boolean enabled) = 7;
    String adjustScreenBrightness(int deltaPercent) = 8;
}
