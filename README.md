# Tapstamp

Tapstamp 是一款离线 Android 记录工具。开始输入时就锁定时间，按回车或发送按钮保存。可以按类别、日、周、月、年查看数据，也可以导出 CSV 或 JSON。

[下载签名 APK](https://github.com/Enoogo/Tapstamp/releases/latest) · Android 7.0 及以上 · `com.enoogo.tapstamp`

## 在折线图中记录文字

点击右上角的齿轮，在 **Settings → Allow text input** 打开文字输入。开关默认关闭，重启后保留选项。启用后，输入 `12.5` 会保存为数字，输入 `休息 5 分钟` 会保存为一条文字记录。留空按回车会重复当前类别最近一次记录的数字。

<p>
  <img src="docs/settings.png" width="32%" alt="设置页中的文字输入开关">
  <img src="docs/chart.png" width="32%" alt="长文字在对应时间点缩略显示，折线与填色在这里断开">
</p>

文字保留时间戳，纵轴值为空。数值图和变化率图在这里断开，后续的第一个数字成为新的变化率基准。周、月、年视图也会分别汇总文字前后的数字。记录总数包含文字，平均值只统计数字。

图上会根据左右时间点的间距缩短文字。间距极小时只显示短刻线，可用图表上方的左右箭头逐条查看。记录列表保留全文。导出文件中的 `text` 保存文字，对应的 `value` 在 CSV 中留空，在 JSON 中为 `null`。

## 从旧版安装

Tapstamp 1.1.0 基于 quicklog-1.0.0 开发。旧版 PulseLog 使用不同的 Android 包名，两款应用可并存，数据各自独立。旧版数据不会自动转入 Tapstamp，请在卸载旧版前先导出需要保留的记录。

## 构建与测试

安装 JDK 21 或更高版本、Android SDK Platform 37 和 Build Tools 37.0.0。设置 `ANDROID_HOME` 或在本地 `local.properties` 中指定 SDK 目录。仓库包含 Gradle Wrapper。

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

在 Windows PowerShell 中使用 `.\gradlew.bat`。APK 生成在 `app/build/outputs/apk/`。如需签名发布，构建前设置环境变量 `KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。未指定密钥库时，Release 构建生成未签名的 APK。请将私钥和密码保存在仓库之外。

## 许可

项目代码使用 [MIT 许可证](LICENSE)。随应用分发的 JetBrains Mono 和 Plus Jakarta Sans 字体使用 [SIL Open Font License 1.1](app/src/main/res/raw/font_licenses.txt)。
