# Tapstamp

Tapstamp 是一款离线 Android 记录工具。开始输入时就锁定时间，按回车或发送按钮保存。可以按类别、日、周、月、年查看数据，也可以用 CSV 或 JSON 备份和恢复记录。

[下载签名 APK](https://github.com/Enoogo/Tapstamp/releases/latest) · Android 7.0 及以上 · `com.enoogo.tapstamp`

## Tapstamp 1.3.0

首页的输入卡片随列表滚动，回到顶部仍可继续未提交的草稿。开始输入时仍会锁定时间。点击左上角的应用图标可查看关于页和项目链接，点击图表标题右侧的信息按钮可查看当前图表的说明。

<p>
  <img src="docs/chart.png" width="32%" alt="首页和图表信息按钮">
  <img src="docs/categories.png" width="32%" alt="分类管理中的搜索、拖动、重命名和删除">
  <img src="docs/about.png" width="32%" alt="Tapstamp 关于页">
</p>

### 键盘与数字

- 在 **Settings → Entry keyboard** 选择 **Number** 或 **Standard**。启动时是否自动弹出键盘由 **Show keyboard on launch** 控制。输入文字仍需打开 **Allow text input**。首次选择键盘布局前，应用会沿用旧版按文字输入开关选择键盘的方式。
- 开启 **Focus new category** 后，进入分类管理会自动聚焦新建名称框并弹出普通键盘。此项默认关闭。
- 点击 **Mean** 或 **Net /min** 等统计卡片，可查看并长按复制完整十进制数值。卡片会按宽度缩小字号，单位已标在标题里。
- **Scientific notation** 默认开启。数字过大、过小或卡片空间不足时，可用科学计数法缩短显示。关闭后，图表、记录详情、历史和编辑框也使用普通十进制。**Wrap long numbers** 默认关闭，开启后允许长数字换行，关闭时单行无法容纳的数值会显示省略号。编辑框始终保留完整值，可以滚动查看。
- **Thousands separators** 默认开启。关闭后，数字不再按每三位插入逗号。这些选项只改变显示，记录仍按双精度浮点数保存，CSV 和 JSON 的数字格式保持兼容。

### 分类管理

点击分类栏最右侧的调节按钮。输入名称即可新建，右上角的放大镜可以搜索全部分类。长按左侧手柄并拖动可排序，筛选时只调整匹配项的位置。点击铅笔可重命名，原有记录和编辑历史会跟随分类保留。

**分类管理右上角齿轮 → Confirm deletion** 默认开启，删除空分类也会询问。关闭后，点击垃圾桶将立即删除该分类及其中所有记录。最后一个分类不能删除。

## 记录和编辑历史

在 **Logged Entries** 中，每条记录右侧从左到右是信息、编辑和删除。点铅笔可以修改数字、文字、日期与本地时间，支持毫秒。保存后，图表和统计会按新时间重新计算。跨日修改后，请到新的日期查看记录。

点信息按钮可查看当前内容、记录时间、创建时间和已保存的位置。编辑历史按修改时间倒序显示，每次列出修改前的内容及时间戳。删除记录也会删除它的编辑历史，可在底部提示中点 **Undo** 撤销。

<p>
  <img src="docs/settings.png" width="32%" alt="设置中的键盘、定位和数字显示选项">
  <img src="docs/entries.png" width="32%" alt="每条记录右侧的信息、编辑和删除按钮">
  <img src="docs/history.png" width="32%" alt="信息页展示数值和时间戳修改前后的差异">
</p>

### 键盘与定位

- **Settings → Show keyboard on launch** 默认开启。启动时自动展开键盘一次。点击输入框外部会收起键盘，向上滑动浏览下方内容时输入区随页面滚动。滚回顶部可继续编辑草稿，键盘保持收起。
- **Settings → Record location** 默认关闭。开启并授权后，每次提交记录时尝试获取一次前台位置，支持大致或精确位置。定位不可用时仍会保存记录。修改记录不会重新定位，关闭开关会停止获取新位置，已保存的位置仍保留在原记录中。

### 导入与导出

1. 进入 **Settings → Export Data**，选择当前类别和时段，或导出所有类别的记录。两种格式均包含数值或原文、毫秒时间戳、创建时间、类别、编辑历史和已保存的坐标及精度。文件为明文，请妥善保管。
2. 在 **Settings → Import Data** 选择 Tapstamp 导出的 CSV 或 JSON，确认记录数后点 **Import**。会合并同名类别，保留不同的本地记录，编号冲突时分配新编号，重复导入同一文件不会反复增加相同记录。解析失败时不会写入部分记录。
3. 导入后，按原类别和原日期查看。变化率等统计值从记录重新计算。导出范围是记录及其所属类别，不包含空类别和应用设置。

兼容 Tapstamp 1.1.0 的导出文件。旧文件未单独保存创建时间，导入时会用记录时间补齐。直接覆盖安装升级会保留数据库中已有的创建时间。

## 在折线图中记录文字

点击右上角的齿轮，在 **Settings → Allow text input** 打开文字输入。开关默认关闭，重启后保留选项。启用后，输入 `12.5` 会保存为数字，输入 `休息 5 分钟` 会保存为一条文字记录。留空按回车会重复当前类别最近一次记录的数字。

文字保留时间戳，纵轴值为空。数值图和变化率图在这里断开，后续的第一个数字成为新的变化率基准。周、月、年视图也会分别汇总文字前后的数字。记录总数包含文字，平均值只统计数字。

图上会根据左右时间点的间距缩短文字。间距极小时只显示短刻线，可用图表上方的左右箭头逐条查看。记录列表保留全文。导出文件中的 `text` 保存文字，对应的 `value` 在 CSV 中留空，在 JSON 中为 `null`。

## 从旧版安装

Tapstamp 1.3.0 可直接覆盖安装到使用相同签名的 1.1.0 或 1.2.0，无需卸载或手动搬迁数据。旧版 PulseLog 使用不同的 Android 包名，两款应用可并存，数据各自独立。旧版数据不会自动转入 Tapstamp，请在卸载旧版前先导出需要保留的记录。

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

图表说明和分类排序使用 Google Material Symbols Rounded 的 [Info](https://github.com/google/material-design-icons/blob/master/symbols/android/info/materialsymbolsrounded/info_24px.xml) 和 [Drag Handle](https://github.com/google/material-design-icons/blob/master/symbols/android/drag_handle/materialsymbolsrounded/drag_handle_24px.xml)。图标颜色由应用主题提供，采用 [Apache License 2.0](app/src/main/res/raw/material_symbols_license.txt)。
