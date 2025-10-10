# Repository Guidelines

## 以瞎猜接口为耻，以认真查询为荣。
## 以模糊执行为耻，以寻求确认为荣。
## 以臆想业务为耻，以人类确认为荣。
## 以创造接口为耻，以复用现有为荣。
## 以跳过验证为耻，以主动测试为荣。
## 以破坏架构为耻，以遵循规范为荣。
## 以假装理解为耻，以诚实无知为荣。
## 以盲目修改为耻，以谨慎重构为荣。

## 项目结构与模块组织
主应用位于pp/src/main/kotlin/beta/HealthMonitor，Compose UI 与业务层共存；视图模型与数据仓库建议按领域在子包分组。资源放在pp/src/main/res，包括主题、字符串与图标；传感器及配置样例可放入docs/以便同步说明。目录pp/src/test用于 JVM 单测，pp/src/androidTest承载仪器测试与 Compose UI 测试用例。

## 构建、测试与开发命令
使用./gradlew assembleDebug生成调试包；./gradlew testDebugUnitTest运行 JUnit 单测；./gradlew connectedAndroidTest在已连接设备或模拟器上执行 Espresso/Compose UI 测试；db logcat结合筛选器HealthMonitor:*定位运行时日志。初次克隆后执行./gradlew lint验证静态检查。

## 代码风格与命名规范
Kotlin 文件采用 4 空格缩进，首选表达式函数与不可变数据结构。Compose 组件命名以Health前缀并以Screen、Card等语义化后缀结尾，例如HealthDashboardScreen。ViewModel 继承ViewModel，以模块名 +ViewModel结束。使用 Kotlin 官方格式化器：./gradlew ktlintFormat（若未启用，请在本地添加 Git hook）。

## 测试指南
单测基于 JUnit4，文件命名遵循FeatureNameTest.kt。Compose UI 测试使用createAndroidComposeRule，放在ndroidTest目录下并以FeatureNameUiTest.kt结尾。新增功能需附带正向与反向用例，关键数据流应覆盖 80% 以上语句。运行db devices确认设备在线后再执行仪器测试。

## 提交与 Pull Request 规范
仓库当前缺少 Git 历史，建议默认遵循 Conventional Commits，例如eat: add sensor repository或ix: handle location permission denial。提交前确保./gradlew assembleDebug与相关测试通过。PR 描述应包含变更摘要、测试结果、截图或日志链接，并在标题中标明模块，例如[sensors]、[ui]。若涉及配置修改，请在docs/追加对应说明。

## 安全与配置提示
本地需在local.properties中配置 sdk.dir=C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk。处理位置信息时遵循最小权限原则，权限对话框前先在 UI 内给出理由提示。密钥或 API Token 一律写入 .env 或 CI 秘密管理，切勿提交到仓库。
