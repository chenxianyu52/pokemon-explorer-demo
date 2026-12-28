# Pokémon Explorer Demo（Pokémon Explorer）

根据需求文档在 OPC 下实现的 Android 面试 Demo：Kotlin + Jetpack Compose + GraphQL（PokéAPI），包含本地 UnitTest 与 Robolectric 测试，并接入 JaCoCo 覆盖率门禁。

## 环境与版本

- Gradle 8.11.1（Wrapper）/ AGP 8.9.0 / Kotlin 2.0.21 / Compose Compiler Plugin 2.0.21
- compileSdk / targetSdk 35，minSdk 26（Android 8.0+）
- Compose BOM 2025.03.00、Material3、Lifecycle 2.8.7、Coroutines 1.8.1
- Apollo Kotlin 4.1.1（`apollo-runtime` + `com.apollographql.apollo` 代码生成插件）、OkHttp 4.12.0（Apollo 底层引擎 / MockWebServer）
- Gson 2.11.0（仅测试用于解析 Apollo 请求体 JSON）
- JUnit 4.13.2、Robolectric 4.16（`sdk=35`）、Compose UI Test
- JDK 17（使用 Android Studio 内置 JBR 即可，本机验证路径：`/Applications/Android Studio.app/Contents/jbr/Contents/Home`）

## 运行与构建

```bash
git clone https://github.com/chenxianyu52/pokemon-explorer-demo.git
cd pokemon-explorer-demo

# 编译 Debug APK
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:assembleDebug

# 运行全部单元测试（含 Robolectric + Compose UI 测试）
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:testDebugUnitTest

# 生成 JaCoCo 报告并执行 100% 逻辑覆盖率门禁
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:jacocoTestReport :app:jacocoLogicCoverageVerification
```

产物：

- APK：`app/build/outputs/apk/debug/app-debug.apk`
- 覆盖率报告：`app/build/reports/jacoco/jacocoTestReport/html/index.html`
- 测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`

## 功能实现（对应需求文档）

| 需求 | 实现 |
| --- | --- |
| 启动 Splash | `SplashScreen.kt`：Canvas 绘制经典精灵球（红/白/黑，居中 180dp）+ “Pokémon Explorer”，展示 1.5s（`SPLASH_DURATION_MS`）后进入欢迎页或搜索页 |
| 首次启动欢迎页（纯文本） | `SplashScreen.kt`（精灵球居中 Splash）+ `WelcomeScreen.kt` + `SharedPrefsLaunchFlagStore`（`welcome_seen` 持久化），再次启动经过 Splash 直接进入搜索页 |
| 主页搜索框边输入边搜索 + 一键清空按钮（空文本时置灰） | `SearchScreen.kt` + `PokemonSearchUiState.canClear`：输入变化后防抖 300ms（`SEARCH_DEBOUNCE_MS`）自动搜索，清空输入时重置结果；搜索框右侧 trailing 清空按钮（`clear_button`，`Icons.Filled.Clear`），支持 IME Search 立即搜索 |
| 按 `name` 模糊搜索 species | `GraphQlPokeApi`：GraphQL `_ilike: "%query%"`，按 `id` 升序 |
| 搜索中显示 loading 图 | `LoadingView`（`ic_loading` 矢量图 + “正在搜索…”，`testTag=loading_view`） |
| 展示 name / capture_rate / 该物种下的 Pokémons | `SpeciesCard`：物种名、捕获率、颜色名、Pokémon 列表 |
| 列表项背景色取 `pokemoncolor.name` | `PokemonColors.backgroundFor/contentFor`（10 种颜色映射 + 自动对比度文字 + 未知颜色兜底） |
| 点击 Pokémon 名字进入详情页 | `DetailScreen.kt` 展示 Pokémon 名与 abilities name；无特性时显示无数据提示 |
| 详情页返回并保留搜索结果 | ViewModel 持有状态，`closeDetail()` 仅清空 `selection`；同时支持系统返回键 |
| 分页（页大小任意） | `DEFAULT_PAGE_SIZE = 5`，通过 `limit/offset` 分页；`pokemonspecies_aggregate` 取总数，上一页/下一页按钮带禁用态与页码标签 |
| 搜索失败可重试 | `retry()` 复用最近一次查询与页码 |

## GraphQL 接口（Apollo Kotlin）

使用 **Apollo Kotlin 4.1.1** 作为 GraphQL 客户端（`apollo-runtime` + `com.apollographql.apollo` Gradle 插件），直接请求 `https://graphql.pokeapi.co/v1beta2`（`GraphQlPokeApi.DEFAULT_URL`），不访问文档中的 `beta.pokeapi.co`（该端点实测返回 HTTP 521）。

- Schema 与查询：`app/src/main/graphql/schema.graphqls`（v1beta2 最小 schema）和 `app/src/main/graphql/SearchSpecies.graphql`。
- 编译期代码生成：Apollo 插件生成 `SearchSpeciesQuery`、响应 Adapter 与类型类（`app/build/generated/source/apollo/pokeapi`）。
- 请求：`client.query(SearchSpeciesQuery(name = "%关键字%", limit, offset)).execute()`；Apollo 自动以 `POST` + `application/json` 发送 `{"operationName":"SearchSpecies","variables":{...},"query":"..."}`，底层由 OkHttp 引擎执行。
- 查询字段：`pokemonspecies` 下的 `id`、`name`、`capture_rate`、`pokemoncolor { id name }`、`pokemons { id name pokemonabilities { id ability { name } } }`，以及 `pokemonspecies_aggregate { aggregate { count } }` 总数。
- 错误处理：`response.exception` 为 `ApolloHttpException` 时映射为 `HTTP <code>`，其余 Apollo 异常映射为 `网络请求失败: ...`；`response.hasErrors()` 映射为 `GraphQL 返回错误: ...`；`data` 为空映射为 `响应缺少 data`，统一抛 `PokeApiException` 由 ViewModel 展示并支持重试。
- 可空字段默认值：`capture_rate` → `0`，`pokemoncolor` → `unknown`，缺失 `aggregate` 回退物种数，无效 `ability` 过滤。

## 代码结构

```
app/src/main/graphql/
├── schema.graphqls              # v1beta2 最小 schema（供 Apollo 生成代码）
└── SearchSpecies.graphql        # SearchSpecies 查询与变量

app/src/main/java/com/xianyu/pokemonexplorer/
├── MainActivity.kt              # ComponentActivity + setContent(PokemonExplorerApp)
├── data/
│   ├── Models.kt                # Pokemon / PokemonSpecies / SearchPage
│   ├── PokeApi.kt               # PokeApi 接口 + PokeApiException
│   ├── GraphQlPokeApi.kt        # Apollo Kotlin GraphQL 客户端（v1beta2）
│   ├── PokemonRepository.kt     # PokemonSearchRepository 接口 + IO 调度封装
│   └── LaunchFlagStore.kt       # 欢迎页标记接口 + SharedPreferences 实现
└── ui/
    ├── PokemonSearchViewModel.kt         # UiState + 搜索/分页/重试/详情状态机
    ├── PokemonExplorerApp.kt               # 根 Composable + 页面路由
    ├── SplashScreen.kt          # 启动 Splash（Canvas 精灵球 + 应用名）
    ├── WelcomeScreen.kt         # 欢迎页
    ├── SearchScreen.kt          # 搜索页、加载/错误/空态、列表、分页栏
    ├── DetailScreen.kt          # 详情页
    └── PokemonColors.kt         # 颜色映射与对比度计算
```

## 测试与覆盖率

测试位于 `app/src/test/java/com/xianyu/pokemonexplorer/`：

- **纯 UnitTest**
  - `GraphQlPokeApiTest`：MockWebServer + Apollo Kotlin，验证默认 v1beta2 端点、Apollo POST GraphQL 请求体（`operationName` / `variables` / `query`）与请求头、响应映射与可空字段默认值、HTTP 521 映射、GraphQL errors、`data` 为空、非法 JSON、网络异常。
  - `PokemonRepositoryTest`：参数转发、异常转 `Result.failure`、协程取消失不吞、默认 IO 调度。
  - `PokemonSearchViewModelTest` / `PokemonSearchViewModelSuspendedTest`：初始状态、欢迎页标记、空查询、清空重置、成功/失败/重试、翻页与禁用、在途请求取消、边输入边搜索防抖与最新查询、清空取消待执行搜索、挂起恢复、同步完成路径、计算属性边界。
  - `PokemonColorsTest`：全部颜色映射、未知颜色兜底、对比度分支。
- **Robolectric**
  - `AndroidPlatformTest`：SharedPreferences 持久化、`PokemonSearchViewModel.factory` 创建与欢迎页标记。
  - `PokemonExplorerAppUiTest`：Compose UI 流程（Splash 精灵球展示与自动跳转、欢迎页→搜索页、清空按钮空态置灰/输入启用、边输入边搜索自动触发与清空重置、清空取消待执行防抖、搜索→详情→返回保留结果、无特性详情与系统返回、加载图→结果、错误→重试、空态隐藏分页、分页状态、IME 搜索）。
  - `MainActivityTest`：真实 `MainActivity` 首次启动流程。

**实测结果（本机）**：`50` 个测试全部通过，0 失败。

JaCoCo 覆盖率：

- 业务逻辑范围（`data/**`、`ui/PokemonSearchViewModel*`、`ui/PokemonColors`）：**行 187/187 = 100%，分支 50/50 = 100%**，由 `jacocoLogicCoverageVerification` 强制校验（低于 100% 构建失败）。
- 全工程（排除 Apollo 构建期生成的 `graphql/**` 类，含 Compose 生成的 `Composer` 重启/分组代码）：行覆盖率约 93.4%（485/519）。剩余未覆盖主要为 Compose 编译器生成分支与 Splash 的 `Canvas` 绘制 lambda（Compose 测试只断言节点存在，未触发真实绘制），不纳入 100% 门禁；所有页面与交互均由 Robolectric Compose 测试覆盖。

## 模拟器实测

在 `Tablet_7X`（Android 15 / API 35，1200x1920）上清空数据后安装并运行当前版本（`v1beta2` + Apollo Kotlin），完整流程实测通过：

- 冷启动先显示 Splash：屏幕正中为经典精灵球图形 + “Pokémon Explorer”，1.5 秒后自动进入欢迎页 → 点击“开始搜索”进入搜索页，搜索框为空时右侧清空按钮置灰；
- 输入 `pika` 后无需点击搜索按钮，约 300ms 防抖后自动显示 Loading 图与“正在搜索…” → 展示 `pikachu` 物种（捕获率 190、颜色 yellow、黄色卡片背景、包含的宝可梦列表），清空按钮变为可用；
- 点击清空按钮 → 输入框与搜索结果立即清空、清空按钮重新置灰；
- 重新输入 `pika` 并点击 `pikachu` 进入详情页（顶部为返回箭头图标），展示名称与特性 `static`、`lightning-rod`；点击返回箭头后搜索结果保留；
- 清空后输入 `a` → 第 1 / 115 页 · 共 574 条，每页 5 条（bulbasaur / ivysaur / venusaur / charmander…）；点击“下一页”切到第 2 页，点击“上一页”回到第 1 页。

截图位于 `screenshots/`：

| 文件 | 内容 |
| --- | --- |
| `00_splash.png` | 启动 Splash（精灵球居中） |
| `01_welcome.png` | 欢迎页 |
| `02_search_empty.png` | 搜索页空态（清空按钮置灰） |
| `03_loading.png` | 输入 `pika` 后自动搜索的 Loading 图 |
| `04_results_pikachu.png` | 搜索结果（pika，清空按钮可用） |
| `05_detail.png` | 详情页（箭头返回键） |
| `06_back_results.png` | 返回后结果保留 |
| `07_page1.png` | 查询 `a` 第 1 页（共 115 页 / 574 条） |
| `08_page2.png` | 查询 `a` 第 2 页 |
| `09_cleared.png` | 点击清空按钮后的重置状态（清空按钮置灰） |
