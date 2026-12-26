# 口算小达人 (QuickMath)

面向小学生的安卓口算练习 App，帮助孩子通过限时心算锻炼数理思维和口算速度。

## 功能（模式一：随机出题）

- **自定义运算类型**：加法、减法、乘法、除法，可任意多选。
- **自定义计算范围**：10 / 20 / 50 / 100 以内（加减法结果不超过所选范围）。
- **自定义题目数量**：10 / 20 / 30 / 50 题。
- **自定义每题限时**：5 / 10 / 15 / 20 / 30 秒，超时自动进入下一题。
- **即时反馈**：答对、答错、超时都会给出提示，并自动进入下一题。
- **成绩记录**：记录每题的用时与对错、总用时、平均用时、最长连对，并保存最近 50 次练习记录。
- **设置记忆**：自动记住上次使用的设置，下次打开直接开始。

## 语音播报（模式一增强）

| 时机 | 播报内容 |
| --- | --- |
| 每道题出现 | 朗读题目（如“8 减 3”），读完才开始计时 |
| 剩余 3 / 2 / 1 秒 | 每声「嘟」+ 朗读 3、2、1 |
| 提交答案 | 答对大声播报“正确”，答错播报“错误”，超时播报“时间到，错误” |
| 练习结束 | 播报答对 / 答错 / 超时数量，最后说“再接再厉” |

- 判定播报时会临时把媒体音量调到最大，播完自动恢复原音量（需要 `MODIFY_AUDIO_SETTINGS` 权限）。
- 首页「语音朗读」开关可随时关闭；关闭后所有流程自动降级为纯视觉提示。
- 语音依赖系统 TTS 引擎（Android 11+ 已通过 `<queries>` 声明可见性）；引擎不可用时静默跳过，不会卡住计时。

## 出题规则

| 运算 | 规则 |
| --- | --- |
| 加法 | 两个加数均为正整数，和不超过计算范围 |
| 减法 | 被减数不超过计算范围，结果为正整数（不会出现负数） |
| 乘法 | 乘数为 2~9 的乘法口诀，范围小于 9 时自动收窄 |
| 除法 | 由乘法口诀反推，保证整除且商在 1~9 之间 |

## 项目结构

```
app/src/main/java/com/mathgame/quickmath
├── MainActivity.kt          // 入口 Activity（Compose）
├── QuickMathApp.kt          // 页面切换
├── GameViewModel.kt         // 游戏状态、计时器、成绩计算
├── data/RecordStore.kt      // SharedPreferences 持久化（成绩 + 设置）
├── logic/QuestionGenerator.kt // 题目生成规则
├── model/GameModels.kt      // 数据模型
└── ui/                      // 首页、答题页、结果页、历史记录
```

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 35）。

```powershell
# Debug 包
.\gradlew.bat assembleDebug

# 安装到已连接的设备/模拟器
adb install -r app\build\outputs\apk\debug\app-debug.apk

# 单元测试（出题规则）
.\gradlew.bat testDebugUnitTest
```

`local.properties` 中的 `sdk.dir` 需指向本机 Android SDK 路径。APK 输出目录：`app/build/outputs/apk/debug/`。

## 网页版

`web/` 是同一套玩法的纯前端版本（手机浏览器自适应，语音朗读走浏览器 SpeechSynthesis）。

- 本地起服务：`python -m http.server 5205 --directory web`，访问 http://localhost:5205/
- 线上：https://game.szfm.top/math-kousuan/ （由 `tank-world/deploy/tunnel` 里的 nginx 容器托管，路由见 `tank-world/game-routes.md`）

## 技术栈

Kotlin + Jetpack Compose（Material 3），minSdk 24 / targetSdk 35，无第三方运行时依赖。
