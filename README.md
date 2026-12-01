# AdbHelper

AdbHelper 是一个用 Kotlin 和 Compose Multiplatform 编写的桌面工具，提供 Android 开发中常用的 ADB 操作。

- 通过 USB 或 WiFi 连接设备。Android 11 及以上支持扫码和配对码。
- 拖入 APK 安装应用，按包名停止、重启、清除数据或卸载应用。
- 查看和过滤 Logcat，记录内存、导出堆转储和分析 HPROF。
- 浏览、下载和删除应用目录中的设备文件，访问范围取决于设备权限。
- 保存自定义命令，使用 `{packageName}` 和 `{deviceSerial}` 引用当前包名和设备。命令使用 `{opsEnv}` 时可在面板中填写对应的值。

## 从源码运行

准备 JDK 21，并安装 [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)。确保终端可以运行 `adb version`，连接 USB 设备时在手机上启用 USB 调试并确认授权。SMAP 分析还需要 Python 3。

```sh
./gradlew run
```

Windows 使用 `gradlew.bat run`。选择设备后，在「App Operations」中输入要操作的应用包名。可用 `adb shell pm list packages` 查询已安装应用的包名。点击「快捷命令」旁的加号可添加命令，例如 `adb shell pm path {packageName}`。

```sh
./gradlew jvmTest
./gradlew packageDistributionForCurrentOS
```

安装包输出到 `build/compose/binaries/main/`。请在目标系统上构建对应的 DMG、MSI 或 DEB。

## WiFi ADB 连接安卓手机

电脑需能执行新版 Android SDK Platform Tools 中的 `adb`，手机和电脑连接同一个 WiFi。

### 扫码连接

1. 在 Android 11 及以上手机打开「开发者选项 → 无线调试」。
2. 在 AdbHelper 顶部点击「WiFi 连接」，默认显示「扫码连接」二维码。
3. 手机点击系统无线调试页面中的「使用二维码配对设备」扫描。请从手机的系统无线调试页面发起扫码。
4. AdbHelper 自动发现扫码手机、配对并连接，确认在线后自动选中手机。将 APK 拖入主界面即可安装，结果显示在控制台。

二维码仅在内存中生成，配对密钥不会保存到配置或日志。二维码等待两分钟后过期，可点击「刷新二维码」重新生成；关闭或切换扫码页会停止等待当前二维码。

### 配对码和手动连接

1. 手机点击「使用配对码配对设备」，保持弹窗打开。桌面切换到「配对码」，搜索并选择「等待配对」服务，也可手动填写手机弹窗中的 IP:端口，然后输入六位配对码并点击「配对」。
2. 配对成功后选择同一手机的「无线连接服务」并点击「连接」。也可切换「已配对 / 手动连接」，填写手机无线调试主页的 IP:端口。**连接端口和配对端口不同。**
3. 连接确认在线后，弹窗关闭，顶部自动选中手机，即可拖入 APK 安装。

后续通常无需重新配对；开启无线调试后 ADB 可自动发现已配对设备，也可再次搜索并连接。手机重启、切换网络或重新开启无线调试后，IP/端口可能变化，请使用手机当前显示的地址。

搜索不到时仍可手动输入；访客 WiFi、AP 隔离或网络限制可能阻止设备互通。旧版 Android 或已经通过 USB 执行 `adb tcpip 5555` 的设备，可以使用手动连接 `IP:5555`；本功能不会自动替旧设备开启 TCP/IP 调试。HDC 模式不显示 WiFi ADB 入口。

参考资料 [Android 官方 ADB 文档](https://developer.android.com/tools/adb)、[AOSP 无线 ADB 架构](https://android.googlesource.com/platform/packages/modules/adb/+/HEAD/docs/dev/adb_wifi.md)。
