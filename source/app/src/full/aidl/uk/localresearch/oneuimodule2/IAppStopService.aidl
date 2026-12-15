package uk.localresearch.oneuimodule2;

interface IAppStopService {
    boolean stopApp(String packageName) = 0;
    String readSetting(String id) = 1;
    boolean writeSetting(String id, String expected, String value) = 2;
    // Reserved Shizuku UserService teardown transaction.
    oneway void destroy() = 16777114;
}
