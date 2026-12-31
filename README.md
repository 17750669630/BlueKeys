<p align="center">
  <img src="docs/images/icon.svg" width="100" alt="BlueKeys 应用图标">
</p>
<h1 align="center">BlueKeys</h1>
<p align="center">把 Android 手机横过来，当作 Mac、Windows 和 Android 设备的蓝牙键盘与触控板。</p>
<p align="center">
  <a href="https://github.com/17750669630/BlueKeys/releases/download/v3.2/BlueKeys.apk"><img src="docs/images/download-android.svg" height="44" alt="下载 BlueKeys 3.2 · Android APK"></a>
</p>
<p align="center">
  Android 9+ · 需要支持蓝牙 HID Device<br>
  <a href="https://github.com/17750669630/BlueKeys/releases/tag/v3.2">v3.2 发布说明</a> &nbsp; · &nbsp; <a href="https://github.com/17750669630/BlueKeys/releases">全部版本</a> &nbsp; · &nbsp; <a href="LICENSE">MIT 许可证</a>
</p>

<p align="center">
  <a href="docs/images/keyboard.png"><img src="docs/images/keyboard.png" width="695" alt="横屏键盘 · Mac 模式下的修饰键、方向键和复制粘贴快捷键"></a>
  <br><em>横屏键盘 · Mac 模式下的修饰键、方向键和复制粘贴快捷键</em>
</p>

## 安装与配对

[下载 BlueKeys 3.2 APK](https://github.com/17750669630/BlueKeys/releases/download/v3.2/BlueKeys.apk)。手机通过标准蓝牙 HID 发送按键和鼠标事件，接收端无需安装软件。

1. 在支持 Bluetooth HID Device 的 Android 9 或更高版本手机上安装应用。打开蓝牙，按提示允许「附近设备」权限。部分厂商可能关闭了 HID Device 功能。
2. 从屏幕左边缘中间向右滑，点「配对」。允许手机被附近设备发现，然后在目标设备的蓝牙设置中添加这台手机，核对并确认配对提示。
3. 点顶部连接状态，选择已配对的目标设备。再次打开左侧设置，点系统名称，在 Mac、Windows 和 Android 中选择。应用会分别记住每台设备的模式。
4. 在目标设备上点进文本框，先试打几个字母。中文输入可直接使用目标设备上的拼音输入法。

<p align="center">
  <a href="docs/images/trackpad.png"><img src="docs/images/trackpad.png" width="695" alt="从右边缘向左滑，切换到触控板。右侧手势区可单指切换应用"></a>
  <br><em>从右边缘向左滑，切换到触控板。右侧手势区可单指切换应用</em>
</p>

## 操作速查

| 操作 | 效果 |
| --- | --- |
| 从右边缘向左滑 | 切换键盘和触控板，下次打开时恢复上次的界面 |
| 从左边缘向右滑 | 配对、断开、切换模式、控制媒体，或调整键盘外观和指针速度 |
| 单指移动、轻点、轻点后再次按住移动 | 移动指针、左击、拖动 |
| 双指上下滑动、轻点、捏合 | 滚动、右击、发送缩放快捷键 |
| 在触控板右侧手势区单指左右滑动 | 切换应用，连续滑动可依次选择 |
| 在右侧手势区上下滑动 | 在 Mac 或 Windows 上打开窗口总览或显示桌面，在 Android 上打开最近任务或通知中心 |
| 点「复制」或「粘贴」 | 触发目标设备的快捷键，使用的是目标设备自己的剪贴板 |

手机系统可能拦截多指操作。切换应用时，建议用右侧的单指手势区。实际按键映射和缩放效果取决于目标系统、键盘布局及当前应用。

### 在 Mac 上发送手机输入的文字

先在 Mac 上添加并切换到 **Unicode Hex Input** 输入源，点选目标输入框。然后在手机上点顶部时间，输入文字并勾选确认后发送。每次最多 120 个字符，暂不支持换行、表情和扩展区汉字。发送时请保持输入框焦点。若出现一串数字，请停止发送并检查 Mac 输入源。

### 连接与隐私

- 连接期间使用前台服务。回到手机桌面后可以保持连接，系统省电策略或从最近任务中划掉应用可能中止服务。可从设置或通知中断开。
- 应用在手机本地保存上次连接的设备地址、各设备的模式和操作偏好。应用未申请互联网权限。输入会发送给当前连接的蓝牙设备，请先确认目标设备。
- 如果能打字但鼠标没有反应，检查目标设备是否只识别了键盘。可以在两端移除旧配对后重新配对。
- Mac 模式已有实机使用反馈。Windows 和 Android 接收端的兼容性仍需更多设备测试。

## 从源码构建

使用 Android Studio 打开仓库根目录，安装 Android SDK Platform 37 和相应的 Build-Tools。项目采用 Java、Android Gradle Plugin 9.5.3 和 Gradle 9.6.0。可使用 Android Studio 自带的 JDK，命令行构建前请配置好 `JAVA_HOME` 和 `ANDROID_HOME`。

```sh
./gradlew :app:assembleDebug
```

Windows 下使用 `gradlew.bat :app:assembleDebug`。调试包输出到 `app/build/outputs/apk/debug/app-debug.apk`。构建正式版时，请在 Android Studio 中选择 Generate Signed App Bundle or APK 并使用自己的密钥。自签名版本通常无法直接覆盖已发布的 APK。

## 许可证

BlueKeys 原创代码和图标采用 [MIT 许可证](LICENSE)。Gradle Wrapper 使用 [Apache 2.0 等上游许可](gradle/wrapper/LICENSE)，见 [NOTICE](gradle/wrapper/NOTICE)。应用运行时使用 Android 系统 API。
