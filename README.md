# Tapstamp

Tapstamp 是一款离线 Android 记录工具。开始输入时就锁定时间，按回车或发送按钮保存。可以按类别、日、周、月、年查看数据，也可以用 CSV 或 JSON 备份和恢复记录。

[下载签名 APK](https://github.com/Enoogo/Tapstamp/releases/latest) · Android 7.0 及以上 · `com.enoogo.tapstamp`

## Tapstamp 1.5.0

Logged entries can now carry an independent remark. Use the small remark button below the main input to attach a remark to the next point, or use the remark button beside a logged entry to add or change one. Remarks are included in entry details, CSV and JSON backups, and the selected-point banner in the Recorded Values chart. The remark editor always uses the standard keyboard.

点击分类标签可以同时选择多个分类，再点一次取消选择。至少保留一个分类，重启后会恢复选择。输入卡片右下角显示写入目标。新记录只写入最后选中的分类，留空回车也只重复这个分类的上一个数字。进入分类管理，点一个分类或新建分类，可切回单选。

<p>
  <img src="docs/chart.png" width="32%" alt="多分类图表与选中的数值">
  <img src="docs/entries.png" width="32%" alt="从图表跳转并高亮对应记录">
  <img src="docs/search.png" width="32%" alt="在选中的分类和时段中搜索">
</p>

### 图表和记录

- **Recorded Values** 和 **Rate of Change** 共用所选分类的配色。每个分类独立连线、计算变化率和汇总值。记录列表按时间倒序混排，显示所属分类。总数和平均值覆盖所选分类，存在多个分类的记录时不计算跨分类净变化率。
- 双指分开或捏合可横向缩放。第二指落下时的中点就是缩放中心。放大后，单指在空白处横划可移动视图。
- 点按数据点查看上方详情和竖向虚线。从已选中的点开始左右拖动可以改选，靠得很近的点也能用左右箭头逐个查看。
- 点数值详情右侧的向下箭头，可在 **Logged Entries** 中跳到并高亮原记录。平均、求和等汇总点会跳到该组最新一条。跳转会清除列表搜索条件。

### 搜索与删除

- **Logged Entries** 数量左侧的放大镜只搜索所选分类和时段。搜索不改变图表、统计或导出范围。
- 顶栏设置左侧的放大镜搜索所有日期和分类。关闭后会恢复原来的视图。两个搜索框都支持文字片段和数字，忽略英文字母大小写，数字可以带千分位逗号。
- **Settings → Confirm deletion** 默认开启，控制单条记录的删除确认。关闭后可直接删除，仍可点 **Undo** 撤销。**Confirm category deletion** 与分类管理里的 **Confirm deletion** 同步。清空数据仍需单独确认。

### 键盘与数字

- 在 **Settings → Entry keyboard** 选择 **Number** 或 **Standard**。启动时是否自动弹出键盘由 **Show keyboard on launch** 控制。输入文字仍需打开 **Allow text input**。首次选择键盘布局前，应用会沿用旧版按文字输入开关选择键盘的方式。
- **Show keyboard on return** 默认关闭。打开后，从后台切回主页会回到输入卡片并弹出所选键盘。正在搜索时会返回搜索框并弹出标准键盘。启动和返回两个开关独立生效。
- 开启 **Focus new category** 后，进入分类管理会自动聚焦新建名称框并弹出普通键盘。此项默认关闭。
- 点击 **Mean** 或 **Net /min** 等统计卡片，可查看并长按复制完整十进制数值。卡片会按宽度缩小字号，单位已标在标题里。
- **Scientific notation** 默认开启。数字过大、过小或卡片空间不足时，可用科学计数法缩短显示。关闭后，图表、记录详情、历史和编辑框也使用普通十进制。**Wrap long numbers** 默认关闭，开启后允许长数字换行，关闭时单行无法容纳的数值会显示省略号。编辑框始终保留完整值，可以滚动查看。
- **Thousands separators** 默认开启。关闭后，数字不再按每三位插入逗号。这些选项只改变显示，记录仍按双精度浮点数保存，CSV 和 JSON 的数字格式保持兼容。

### 分类管理

点击分类栏最右侧的调节按钮。输入名称即可新建，右上角的放大镜可以搜索全部分类。长按左侧手柄并拖动可排序，筛选时只调整匹配项的位置。点击铅笔可重命名，原有记录和编辑历史会跟随分类保留。

**分类管理右上角齿轮 → Confirm deletion** 默认开启，删除空分类也会询问。关闭后，点击垃圾桶将立即删除该分类及其中所有记录。最后一个分类不能删除。

<p>
  <img src="docs/categories.png" width="32%" alt="分类管理与排序">
  <img src="docs/deletion.png" width="32%" alt="单条记录和分类的删除确认设置">
  <img src="docs/about.png" width="32%" alt="Tapstamp 1.4.0 关于页">
</p>

## 记录和编辑历史

在 **Logged Entries** 中，每条记录右侧从左到右是信息、编辑和删除。点铅笔可以修改数字、文字、日期与本地时间，支持毫秒。保存后，图表和统计会按新时间重新计算。跨日修改后，请到新的日期查看记录。

点信息按钮可查看当前内容、记录时间、创建时间和已保存的位置。编辑历史按修改时间倒序显示，每次列出修改前的内容及时间戳。删除记录也会删除它的编辑历史，可在底部提示中点 **Undo** 撤销。

<p>
  <img src="docs/settings.png" width="32%" alt="设置中的键盘、定位和数字显示选项">
  <img src="docs/global.png" width="32%" alt="跨分类和日期搜索">
  <img src="docs/history.png" width="32%" alt="信息页展示数值和时间戳修改前后的差异">
</p>

### 键盘与定位

- **Settings → Show keyboard on launch** 默认开启。启动时自动展开键盘一次。点击输入框外部会收起键盘，向上滑动浏览下方内容时输入区随页面滚动。滚回顶部可继续编辑草稿，键盘保持收起。
- **Settings → Record location** 默认关闭。开启并授权后，每次提交记录时尝试获取一次前台位置，支持大致或精确位置。定位不可用时仍会保存记录。修改记录不会重新定位，关闭开关会停止获取新位置，已保存的位置仍保留在原记录中。

### 导入与导出

1. 进入 **Settings → Export Data**，选择当前勾选的分类和时段，或导出所有类别的记录。两种格式均包含数值或原文、毫秒时间戳、创建时间、类别、编辑历史和已保存的坐标及精度。文件为明文，请妥善保管。
2. 在 **Settings → Import Data** 选择 Tapstamp 导出的 CSV 或 JSON，确认记录数后点 **Import**。会合并同名类别，保留不同的本地记录，编号冲突时分配新编号，重复导入同一文件不会反复增加相同记录。解析失败时不会写入部分记录。
3. 导入后，按原类别和原日期查看。变化率等统计值从记录重新计算。导出范围是记录及其所属类别，不包含空类别和应用设置。

兼容 Tapstamp 1.1.0 的导出文件。旧文件未单独保存创建时间，导入时会用记录时间补齐。直接覆盖安装升级会保留数据库中已有的创建时间。

## 在折线图中记录文字

点击右上角的齿轮，在 **Settings → Allow text input** 打开文字输入。开关默认关闭，重启后保留选项。启用后，输入 `12.5` 会保存为数字，输入 `休息 5 分钟` 会保存为一条文字记录。留空按回车会重复当前类别最近一次记录的数字。

文字保留时间戳，纵轴值为空。数值图和变化率图在这里断开，后续的第一个数字成为新的变化率基准。周、月、年视图也会分别汇总文字前后的数字。记录总数包含文字，平均值只统计数字。

图上会根据左右时间点的间距缩短文字。间距极小时只显示短刻线，可用图表上方的左右箭头逐条查看。记录列表保留全文。导出文件中的 `text` 保存文字，对应的 `value` 在 CSV 中留空，在 JSON 中为 `null`。

## 从旧版安装

Tapstamp 1.5.0 可直接覆盖安装到使用相同签名的 1.1.0、1.2.0、1.3.0 或 1.4.0，无需卸载或手动搬迁数据。旧版 PulseLog 使用不同的 Android 包名，两款应用可并存，数据各自独立。旧版数据不会自动转入 Tapstamp，请在卸载旧版前先导出需要保留的记录。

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

应用图标与操作图标均使用 Google [Material Symbols Rounded](https://github.com/google/material-design-icons/tree/master/symbols/android)，采用 [Apache License 2.0](app/src/main/res/raw/material_symbols_license.txt)。启动图标使用 Timeline 符号和 Tapstamp 配色，其余图标由应用主题着色。
