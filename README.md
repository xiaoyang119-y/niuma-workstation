# 牛马的工位 v3.0

把常用网站做成手机桌面式应用图标，支持账号加密填充、使用统计、日程提醒、桌面小组件、在线文案和应用内更新检查。

## 运行

- JDK 17
- Android SDK 34
- Gradle 8.9
- minSdk 26，targetSdk/compileSdk 34

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug
```

APK 路径：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 覆盖升级

v3 没有改变 Room 数据库版本，仍为 version 2，并保留 `MIGRATION_1_2`。从 v1/v2 覆盖安装时，链接、打开次数、排序、置顶、账号密文和日程均不会因数据库升级丢失。

注意：必须使用相同包名和签名覆盖安装；卸载后本地数据会被清除。

## v3 更新内容

### 账号保存与填充

- 在网页登录页点击右上角钥匙图标，可读取当前账号密码并保存到本应用。
- 网页提交登录时，会弹出是否保存到加密密码库的确认。
- 一个网站可保存多个账号；WebView 顶部账号胶囊可一键填充和切换。
- 密码使用 Android Keystore + AES/GCM 加密，不保存明文，不参与远程配置同步。
- 填充仅作用于应用内置 WebView，不支持 Chrome 或其他 App 的系统级自动填充。

### 每日文案

- 默认接入公开在线文案源，内容可动态更新；网络失败时使用本地文案。
- 用户可在“设置”中关闭在线文案。
- 管理者 AI 文案接口和远程配置不在普通设置页展示：连续点击设置页版本号 7 次进入隐藏管理员面板。
- `server/ai-quote-worker.js` 是可选的 Cloudflare Workers AI 文案服务示例。AI 密钥或平台绑定只放在服务端，不能写进 APK。

### 性能

- 首页不再订阅全部日程，只查询最近一条未完成日程。
- 日程页使用懒加载列表；小组件通过协程异步读取数据库。

### 应用内更新

- 隐藏管理员面板可填写远程 JSON/更新清单地址。
- App 启动时静默检查 `update` 节点；发现新版本后弹窗，通过系统 DownloadManager 下载并调起安装器。
- 这是整包 APK 更新，不是免安装的 dex/so 热修复。

更新清单示例见 `update-manifest.example.json`：

```json
{
  "versionCode": 3,
  "update": {
    "versionCode": 4,
    "versionName": "3.0.1",
    "apkUrl": "https://你的静态地址/niuma.apk",
    "notes": "修复问题",
    "force": false
  }
}
```

## 以后发布更新的方法

1. 修改 `app/build.gradle.kts` 中的 `versionCode` 和 `versionName`。
2. 构建新 APK。
3. 把 APK 上传到可直接下载的 HTTPS 静态地址，例如 GitHub Release、对象存储或 Nginx。
4. 更新 JSON 清单中的 `versionCode`、`versionName`、`apkUrl` 和更新说明。
5. 把 JSON 地址填入隐藏管理员面板；已安装 App 会在启动或手动检查时发现新版本。

如果把 APK、更新说明和发布地址交给开发助手，可由助手生成清单和上传命令；真正上传仍需要对应的 GitHub、对象存储或服务器授权。

## 远程配置

远程 JSON 可包含 `quotes`、`links` 和 `update`。同步不会覆盖用户手动编辑的链接、排序、次数、置顶、账号和日程，也不会删除本地链接。

## 测试链接

首次启动不预置任何链接。以下链接仅用于人工测试：

```text
https://a5f82502179ad7cd9.app.workbuddy.host/#/admin
https://ziyuli.app.workbuddy.host/?sharecode=ZUL6QKUAUN&view=admin
```

第二个链接的 query 参数会原样保存并加载。
