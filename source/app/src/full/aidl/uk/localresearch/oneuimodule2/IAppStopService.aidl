package uk.localresearch.oneuimodule2;

interface IAppStopService {
    boolean stopApp(String packageName) = 0;
    // Reserved Shizuku UserService teardown transaction.
    oneway void destroy() = 16777114;
}
