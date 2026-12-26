# YouTube Ad Skip · YT 自动跳过广告

这个 LSPosed 模块会在 YouTube 的「跳过广告」按钮可用时自动点击。倒计时照常进行，不可跳过的广告会正常播放。

**[下载 v1.0.0 APK](https://github.com/vanc114514/youtube-ad-skip/releases/download/v1.0.0/YTSkipTap-1.0.0.apk)** · [版本记录](https://github.com/vanc114514/youtube-ad-skip/releases)

需要 Android 8.0 或更高版本、支持传统 Xposed API 82 的 LSPosed 和官方 YouTube 安卓客户端（`com.google.android.youtube`）。安装后没有桌面图标，无需开启无障碍服务。模块 APK 没有申请权限。

## 使用

1. 从上方链接下载并安装 `YTSkipTap-1.0.0.apk`。
2. 在 LSPosed 管理器的「模块」中启用「YT 自动跳过广告」，作用域只勾选 YouTube。
3. 到系统设置的 YouTube 应用信息页点「强行停止」，然后重新打开 YouTube。更新或停用模块后也要重启 YouTube 进程。
4. 在前台播放带可跳过广告的视频。倒计时结束并出现可用的跳过按钮后，观察是否自动回到视频或进入下一条广告。也可以在横屏全屏模式下检查。

## 工作范围和排查

- 只在前台、窗口有焦点且未进入画中画时检查。模块监听布局变化，每次检查至少间隔 150 毫秒，同时每 400 毫秒复查一次，以处理只改变可用状态的按钮。
- 通过控件 ID 和简体中文、繁体中文、英文按钮文字或无障碍描述识别。单独的“跳过”“Skip”等短词必须匹配已知的广告控件 ID。匹配后使用 Android 的 `performClick()`，不模拟坐标触摸。持续显示的同一个按钮处理成功后不会连点。
- 不快进倒计时，不处理不可跳过的广告。若 YouTube 改名、使用自绘控件、以其他语言显示按钮或未提供可识别的文字，模块可能无法识别。
- 在 LSPosed 模块日志中搜索 `[YTSkipTap]`。`active` 表示监视器已注册，`skip clicked` 表示控件已接受点击，仍需通过播放器确认实际跳过。若没有 `active`，先检查模块开关和作用域并强行停止 YouTube 再启动。若已有 `active` 却一直没有点击记录，可对照 YouTube 版本、界面语言、按钮文字和所在控件 ID 排查。
- 模块只记录注册、点击和异常类型。不会记录视频、账号、屏幕内容或上传数据。

## Windows x64 构建

在项目根目录执行以下命令。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

构建脚本优先使用本地 JDK，建议 JDK 17。缺少工具时将下载 Microsoft OpenJDK 17、Android 35 平台、Build Tools 35.0.0 及仅编译依赖的 Xposed API 82，校验 SHA-256 后使用。需要系统自带的 curl.exe 和 tar.exe。依赖缓存保存在 `.tools`。脚本运行模拟控件树测试，编译、对齐、签名并验证 APK。

每个全新的构建目录都将生成独立签名。请单独妥善保管项目根目录下的 `.signing`，其中包含签名密钥和密码。需要覆盖安装时，请沿用原有签名。源码压缩包不含签名材料。

## 验证与参考

在 Android 15、YouTube 21.50.522 中文界面上实测，竖屏和横屏全屏均自动点击了可用的跳过按钮，随后进入正片。横屏测试中遇到两条连续广告，第二条可跳过。测试期间 YouTube 曾有一次触摸无响应，重启后恢复，原因尚未确定。

本地通过 53 项模拟检查，以及 APK 签名、对齐、入口和作用域检查。常见按钮 ID 参考了 [GKD 订阅](https://github.com/gkd-kit/subscription/blob/main/src/apps/com.google.android.youtube.ts) 及 [AIsouler 订阅](https://github.com/AIsouler/GKD_subscription/blob/main/src/apps/com.google.android.youtube.ts) 中的公开记录。
