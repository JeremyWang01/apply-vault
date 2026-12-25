# 申请账号保险箱 · Android APK 版

**版本 1.0.0** · 文件 `ApplyVault-Android-1.0.0.apk` · 71,100 字节
SHA-256：`040d4981d8af176c281b2aacc71bfae03a3b2f81e6c8900a9be8667830ef8da0`

**手机直接下载**：https://jeremywang01.github.io/apply-vault/ApplyVault-Android-1.0.0.apk

- 包名：`io.github.jeremywang01.applyvault`
- 最低 Android 8.0（API 26），targetSdk 34
- 面向 **HarmonyOS 7 的卓易通**（通过安装本地 APK 使用）
- **测试环境**：Android 14 模拟器 + Android System WebView **113.0.5672.136**。**尚未在 HarmonyOS 7 真机的卓易通里实测**（我这里没有真机）；如页面打不开、WebView 太旧或字体/键盘异常，把截图或「设置 → 关于」的内核版本发我。

> 华为开发者联盟说明：HarmonyOS 7 仍可以用卓易通安装 APK。参考
> [华为开发者联盟 · 卓易通在 HarmonyOS 7](https://developer.huawei.com.cn/consumer/cn/blog/topic/03218497895520054)。

## 一、装到手机

1. 把 `ApplyVault-Android-1.0.0.apk` 传到手机（华为分享、USB、微信文件均可）。
2. 打开 **卓易通** → **我的** → **文件互传**（部分版本叫“安装本地 APK”）→ 允许文件权限 → 选中这个 APK → 安装。
   - 如果从文件管理器点 APK，没有直接安装，就选「用卓易通打开」。
   - 系统会提示“未知来源 / 未通过应用市场”；这是本地自签名 APK 的正常提示。只要是从这里拿到的文件就装。
3. 桌面打开「申请账号保险箱」→ 点右上角 **设置主密码**（≥10 个字符，自定）；记住这个密码。
4. 以后点开学校卡片 → 点 **打开登录**，会在 App 自带浏览器里打开。右上角 **↗** 可以用系统浏览器打开当前页。

### 把旧网页版的数据迁过来

旧网页版 `https://jeremywang01.github.io/apply-vault/` 的保险箱数据**不会自动出现在 APK 里**（两者是独立的本地存储）：

1. 在旧网页版解锁 → 最下方「保险箱」→ **导出加密备份**，得到 `apply-vault-backup-YYYYMMDD.json`。
2. 把 JSON 传到手机（用微信/华为分享等）。
3. 打开 APK → 解锁 → 最下方「保险箱」→ **导入备份** → 选择这个 JSON → 确认覆盖。
4. 输入**导出这个备份时的主密码**解锁即可。之后可以点「更改主密码」。

换手机也同理：导出 → 用同一主密码导入。

## 二、这版的改动

| 项目 | 内容 |
|---|---|
| 页面 | 与 PWA 相同的 34 个学校/系统入口在 APK 本地资源里，**可离线打开** |
| 数据 | 同一套 PBKDF2-SHA256（210,000 次）→ AES-256-GCM；只存在本 App 的 WebView localStorage |
| 登录入口 | 点「打开登录」→ App 内置浏览器（Android System WebView，Chromium 内核） |
| 自动填试点 | **UC Application**、**Common App**、**King's Apply (KCL)** |
| 新按钮 | 内置浏览器右上角 **↗** = 用系统浏览器；顶部「重填」= 再试一次自动填 |
| 剪贴板 | 复制邮箱/密码走系统剪贴板，Android 13+ 标记为敏感内容 |
| 备份 | 导出走系统文件选择器（SAF）；导入走系统文件选择器 |
| 原文规则 | 确认框（导入覆盖、清空等）改用原生 Android 对话框 |

## 三、自动填怎么用

1. 先在保险箱里解锁（未解锁时不会填，已验证）。
2. 点学校卡片 → **打开登录**。
3. 内置浏览器加载登录页后，在 **UC Application / Common App / King's Apply** 会尝试：
   - 把该条目的**邮箱**（如果邮箱为空，用用户名）填入邮箱/用户名框；
   - 把**密码**填入密码框；
   - 顶部变绿色提示「✅ 已自动填入：邮箱和密码」。**不会自动点登录 / 提交**，请自己检查后手动点。
4. UC Application 的登录表单默认藏在「Sign in」弹层里，App 会自动点出这个弹层；Common App 的登录页会自己跳到 `/login`。
5. 自动填失败时（页面改版、网络没加载完、SSO/验证码/2FA 等）：点 **重填** 再试；或点右上角 **↗** 用系统浏览器手动登录。

### 白名单与隐私

- 只有域名严格等于以下三者时才注入：
  - `apply.universityofcalifornia.edu`（UC Application）
  - `apply.commonapp.org`（Common App）
  - `apply.kcl.ac.uk`（KCL）
- 页面跳到 SSO、验证码或其他域名时不会填。
- 其他 31 个学校仍能在 App 内置浏览器里打开浏览，但**不自动填**（会显示「这所学校尚未适配自动填」）；可以返回保险箱用「复制邮箱 / 复制密码」，或点 ↗ 用系统浏览器。
- **自动填只对 App 自己的内置浏览器有效**；系统 Chrome、华为浏览器、Safari 不会被自动填。要系统级自动填只能另装系统密码管理器（如 Bitwarden / 1Password），本 App 不做这件事。
- 测试用的都是假账号（`uc-test@example.com` 等），没有点过任何学校的登录按钮。

## 四、安全边界

- 主密码不会保存/上传；忘记主密码无法找回（只能清空本机数据重设）。
- 8 分钟无操作自动锁定；重新打开 App 也要解锁。
- 页面不向第三方发送账号数据；只有你点「打开登录」后才会加载对应学校网站。
- 数据只在当前手机的 App 里；不跨设备同步；卸载 App、清除 App 数据或在系统里“清除数据”会删掉保险箱 —— 请定期「导出加密备份」。
- APK 本身**不含任何账号数据**（账号只在安装后由你输入，用主密码加密）。
- 这是本地自签名 APK，不是应用商店版本；以后更新要用同一张签名证书（`android/keystore/applyvault-release.jks`），所以不要删除该文件。
- 没有加禁止截屏（FLAG_SECURE）；如在意，请避免把解锁后的页面留在系统最近任务里。

## 五、测试记录（2026-12-25）

| 测试 | 结果 |
|---|---|
| Android 14 模拟器安装、启动、34 个卡片 | ✅ |
| 设置主密码 → 保存 3 条假账号 → localStorage 无明文 | ✅（只有 salt/iv/ct） |
| UC Application 登录页（含自动点出 Sign in 弹层）自动填 | ✅ 字段值匹配，页面内可见 |
| Common App `/login` 自动填 | ✅ 字段值匹配，页面内可见 |
| KCL King's Apply 自动填 | ✅（为此加入了 Sectigo Public Server Authentication Root R46 公共根证书；Android 14 模拟器 CA 库缺这个根） |
| 保险箱锁定时点「打开登录」：不填 | ✅ 邮箱/密码框保持空 |
| 导出加密备份（SAF）→ 导入覆盖（原生确认框）→ 重新解锁 | ✅ 3 条数据恢复 |
| 重启 App：先锁定，数据还在；再解锁 | ✅ |
| logcat 无测试邮箱/密码明文 | ✅ |

截图在 `screenshots/`：`emu_main.png`、`emu_ucapp.png`、`emu_commonapp.png`、`emu_kcl.png`、`emu_import_confirm.png`。

## 六、代码与重新构建

- `src/io/github/jeremywang01/applyvault/MainActivity.java`：保险箱 WebView（`https://appassets.androidplatform.net/index.html` 由 shouldInterceptRequest 从 assets 返回）、桥接（openLogin / copyText / exportBackup）、文件选择、确认框。
- `src/io/github/jeremywang01/applyvault/BrowserActivity.java`：内置浏览器、地址栏、白名单、自动填注入、重填、↗ 系统浏览器。
- `assets/index.html`：网页版页面 + Android 适配（识别 `window.AndroidVault`，替换「打开登录」点击行为）。
- `assets/autofill.js`：三所学校的精确 selector 和 500ms 轮询（最多 20s）。
- `res/xml/network_security_config.xml` + `res/raw/sectigo_public_server_auth_root_r46.pem`：Sectigo 公共根证书。
- 构建（不需要 Gradle）：
  ```bash
  cd android
  ./build.sh release   # 生成 dist/ApplyVault-1.0.0.apk
  ./build.sh debug     # 生成带 android:debuggable 的调试包
  ```
  需要 `ANDROID_HOME`、build-tools 36、platform android-34、JDK；`javac` 以 `-source 8 -target 8` 编译。
- 签名密钥：`keystore/applyvault-release.jks`（密码在 `keystore/applyvault-release.pass`，权限 600）。**不要把 keystore 和密码放到公开仓库/聊天里。**
- 签名证书 SHA-256：`3C:89:99:36:64:51:79:8B:4A:92:A2:B9:FC:8B:55:0E:BC:4F:68:C0:41:C3:75:A7:20:8C:0F:8A:B3:CA:D7:BE`
- APK SHA-256：见本文件开头（`android/dist` 与根目录 `ApplyVault-Android-1.0.0.apk` 相同）。
