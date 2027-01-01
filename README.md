<p align="center">
  <img src="docs/images/icon.svg" width="100" alt="BlueKeys 应用图标">
</p>
<h1 align="center">BlueKeys</h1>
<p align="center">把 Android 手机横过来，当作 Mac、Windows 和 Android 设备的蓝牙键盘与触控板。</p>
<p align="center">
  <a href="https://github.com/17750669630/BlueKeys/releases/download/v3.4.2/BlueKeys-stream-3.4.2.apk"><img src="docs/images/download-android.svg" height="44" alt="下载 BlueKeys 3.4.2 · Android APK"></a>
</p>
<p align="center">
  Android 9+ · 需要支持蓝牙 HID Device<br>
  <a href="https://github.com/17750669630/BlueKeys/releases/tag/v3.4.2">v3.4.2 发布说明</a> &nbsp; · &nbsp; <a href="https://github.com/17750669630/BlueKeys/releases">全部版本</a> &nbsp; · &nbsp; <a href="LICENSE">MIT 许可证</a>
</p>

## 用手机口述，直接写进 Mac 光标处

**按住说话，手机边听边出字，松手整句上屏。** 比如在编辑器里点好光标，说「帮我给这个 API 加一个超时重试」。还没说完就能在手机上看见预览。想重说就上滑取消。只想输入文字，轻点语音键关闭「文字发完自动回车」。

**说完几乎不用等**，因为 Mac 在你说话时就开始识别。10 秒中英混合样音在录音期间每轮更新 14 次，预热后首次出字中位数为 1.65 秒，模拟松手到收到整句只需 **89.1 毫秒**（5 轮中位数）。测试在 Mac 本机回环运行，不包含真实 Wi-Fi 和目标应用上屏耗时。[逐轮数据与复现脚本](https://github.com/17750669630/ADBLink/tree/main/Tests/voice)

> **流式语音配套下载**　[BlueKeys 3.4.2 · Android APK](https://github.com/17750669630/BlueKeys/releases/download/v3.4.2/BlueKeys-stream-3.4.2.apk) · [ADBLink 1.5.3 · macOS ZIP](https://github.com/17750669630/ADBLink/releases/download/v1.5.3/ADBLink-1.5.3.zip)
>
> 在 Mac 上开启「语音输入」，用手机轻点触控板语音键扫码绑定。两端连接同一局域网，无需开启无线调试。[扫码绑定、语音口令与离线模式](VOICE.md)

<p align="center">
  <a href="docs/images/keyboard.png"><img src="docs/images/keyboard.png" width="695" alt="横屏键盘 · Mac 模式下的修饰键、方向键和复制粘贴快捷键"></a>
  <br><em>横屏键盘 · Mac 模式下的修饰键、方向键和复制粘贴快捷键</em>
</p>

## 安装与配对

[下载 BlueKeys 3.4.2 APK](https://github.com/17750669630/BlueKeys/releases/download/v3.4.2/BlueKeys-stream-3.4.2.apk)。手机通过标准蓝牙 HID 发送按键和鼠标事件，单独使用键盘和触控板时，接收端无需安装软件。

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

点顶部时间，用手机输入法编辑文字。已绑定的 Mac 可通过 ADBLink 在局域网内直接接收，无需切换输入法。用纯蓝牙发送中文时，请先在 Mac 上添加并切换到 **Unicode Hex Input**，发送期间保持焦点。若出现一串数字，请停止发送并检查输入源。详见[两种输入方式](VOICE.md)。

### 连接与隐私

- 连接期间使用前台服务。回到手机桌面后可以保持连接，系统省电策略或从最近任务中划掉应用可能中止服务。可从设置或通知中断开。
- 应用在手机本地保存上次连接的设备地址、各设备的模式和操作偏好。蓝牙按键会发送给当前连接的设备。使用语音和文字直传前，请另行确认绑定的 Mac。
- 语音使用麦克风，扫码使用相机。连接 Mac 需要网络权限，按住期间音频已加密传至绑定的 Mac，上滑取消无法撤回已传输的音频。选择「仅用手机」可用本地模型离线识别。
- 如果能打字但鼠标没有反应，检查目标设备是否只识别了键盘。可以在两端移除旧配对后重新配对。
- Mac 模式已有实机使用反馈。Windows 和 Android 接收端的兼容性仍需更多设备测试。

## 从源码构建

使用 Android Studio 打开仓库根目录，安装 Android SDK Platform 37 和相应的 Build-Tools。项目采用 Java、Android Gradle Plugin 9.5.3 和 Gradle 9.6.0。可使用 Android Studio 自带的 JDK，命令行构建前请配置好 `JAVA_HOME` 和 `ANDROID_HOME`。

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows 下使用 `gradlew.bat :app:assembleDebug`。调试包输出到 `app/build/outputs/apk/debug/app-debug.apk`。构建正式版时，请在 Android Studio 中选择 Generate Signed App Bundle or APK 并使用自己的密钥。自签名版本通常无法直接覆盖已发布的 APK。

首次构建会下载并校验 [Vosk 中文模型](https://alphacephei.com/vosk/models)，也可将原始压缩包放到 `out/voice/vosk-model-small-cn-0.22.zip`。[13 个测试](app/src/test/java/io/bluekeys)覆盖长按松开、上滑取消、配对、断线回退、键盘事件和自动回车等行为。流式协议与延迟测试需要两个项目，见 [ADBLink 测试说明](https://github.com/17750669630/ADBLink/tree/main/Tests/voice)。

## 许可证

BlueKeys 原创代码和图标采用 [MIT 许可证](LICENSE)。Gradle Wrapper 使用 [Apache 2.0 等上游许可](gradle/wrapper/LICENSE)，见 [NOTICE](gradle/wrapper/NOTICE)。语音依赖及授权见 [Vosk、中文模型与 JNA 声明](app/src/main/assets/voice-notices.txt)。扫码使用 [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) 和 [ZXing](https://github.com/zxing/zxing)，另依赖 [AndroidX Core](https://developer.android.com/jetpack/androidx/releases/core)。各组件保留上游许可。
