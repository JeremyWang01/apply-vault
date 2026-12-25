# 申请账号保险箱 · Android APK 版

**版本 1.2.0** · 文件 `ApplyVault-Android-1.2.0.apk` · 153,236 字节
SHA-256：`0e09134121971c135019c001fb54f6ab2a6ff8603d2ef59f6a89ad99ba9a5c6e`

**手机直接下载**：https://jeremywang01.github.io/apply-vault/ApplyVault-Android-1.2.0.apk

- 包名：`io.github.jeremywang01.applyvault`
- 最低 Android 8.0（API 26），targetSdk 34，versionCode 3
- 面向 **HarmonyOS 7 的卓易通**（通过安装本地 APK 使用）
- **测试环境**：Android 14 模拟器 + Android System WebView **113.0.5672.136**。**尚未在 HarmonyOS 7 真机的卓易通里实测**（我这里没有真机）；如页面打不开、WebView 太旧或字体/键盘异常，把截图或「设置 → 关于」的内核版本发我。

> 华为开发者联盟说明：HarmonyOS 7 仍可以用卓易通安装 APK。参考
> [华为开发者联盟 · 卓易通在 HarmonyOS 7](https://developer.huawei.com.cn/consumer/cn/blog/topic/03218497895520054)。

## 一、装到手机

1. 把 `ApplyVault-Android-1.2.0.apk` 传到手机（华为分享、USB、微信文件均可）。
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

## 二、版本更新（1.1.0 → 1.2.0）

| 项目 | 内容 |
|---|---|
| **Chrome 密码 CSV 导入** | 支持 Chrome / Google Password Manager 导出的 `Chrome Passwords.csv`；CSV 的 `username` 写入「用户名」；详见第四节 |
| **面对面扫码分享** | 两台手机都可安装 App，3 步二维码握手 + 8 位安全码；ECDH P-256 → HKDF-SHA256 → AES-256-GCM；不经过服务器（见第五节） |
| 链接修复 | 修复 5 个登录入口：College Board、UCLA、UNC、UVA、UCL（详见 `LOGIN-TEST.md`） |
| 全部入口测试 | 34 个入口全量实际点击测试；可用性结果见 `LOGIN-TEST.md` |
| 页面 | 34 个学校/系统入口在 APK 本地资源里，**可离线打开** |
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

### 直接登录会自动保存吗？

**不会。** 在系统 Chrome 或其他浏览器里登录，本 App 读不到那些输入；在 App 的内置浏览器里，当前版本也只是（对 3 个试点）自动填，**不会捕获你新输入的用户名 / 密码，也不会自动写回保险箱**。Chrome 自己的「保存密码」提示属于 Chrome 密码管理器，和本 App 的保险箱是两套独立存储。要保存：回到学校卡片手动填 用户名 / 密码；或用下面的 Chrome CSV 导入。

## 四、从 Chrome 密码管理器导入 CSV（1.2.0 新增）

Chrome / Google Password Manager（以及 Edge 等同类格式）导出的 CSV 可以直接导入；**包含用户名**。

1. 导出：Chrome → 设置 →「Google 密码管理工具」/「自动填充和密码」→ 设置 → **导出密码与通行密钥** → 下载文件（Android Chrome；电脑版同样在设置里）。导出会要求验证身份。
2. 文件通常叫 `Chrome Passwords.csv`，列为 `name,url,username,password,note`。把它传到手机（华为分享 / USB / 微信）。
3. 打开 App → 解锁 → 最下方「保险箱」→ **导入 Chrome 密码 CSV** → 选择该 CSV。
4. App 会列出**匹配到 34 个申请入口域名**的行；其他网站（例如 Gmail、银行）不会导入。已有保存内容的学校默认**不勾选**，避免误覆盖；勾选后点「导入选中的 N 个账号」→ 确认 → 用主密码加密保存。
   - CSV 的 `username` → 保险箱「用户名」原样写入（如果看起来是邮箱且原「邮箱」为空，也会填进邮箱）。
   - CSV 的 `password` → 密码。
   - CSV 的 `note` → 「备注」（只在原备注为空时写入）；`extra`（申请号 / 学号）不会有变化。
   - 同一学校有多条匹配时，界面会出现下拉选择；默认优先当前账号或与当前登录入口 host 相同的那条。
   - 导入完成后建议把这条明文 CSV 从手机删除（Chrome 导出的是未加密 CSV；App 只在本地读它，不上传）。
5. 源码 / 导入逻辑：`assets/index.html` 里 `parseChromeCsv` / `buildChromeImportModel`；不会联网。

**注意：** 本功能只在 Android APK 1.2.0 里；网页版 PWA 尚未加这个按钮。Chrome 自己的密码管理器（手机 / 电脑）与这个 App 的保险箱是两套独立存储，互相不会自动同步；CSV 导入只是把 Chrome 的账号复制过来。
官方说明：https://support.google.com/chrome/answer/13068232

## 五、面对面扫码分享（1.1.0 新增）

**两台手机都必须装 1.1.0 或以上的同一个 App**。全程本地、无服务器、无网络传输；两台手机不用连同一个 Wi‑Fi。

### 操作步骤

1. **发送方**：解锁 → 学校卡片 → 点 **分享密码** → 出现第 1 个二维码（邀请码 A）。
2. **接收方**：解锁 → 最下方保险箱 → **扫码接收分享** → 点 **打开相机扫码** → 扫 A。
   - 接收方随后显示第 2 个二维码（回应码 B）和 8 位**安全码**。
3. **发送方**：点 **我已扫对方回应码** → 扫 B。此时两台手机都会显示 8 位安全码。
   - **必须核对两边数字完全一致**；不一致立即取消。
   - 发送方点 **安全码一致，生成密码码** → 出现第 3 个二维码（密码码 C）。
4. **接收方**：点 **继续扫对方的密码码** → 扫 C → 看到学校、邮箱、用户名、密码、申请号预览 → 点 **保存到我的保险箱**（已有同一学校时会确认是否覆盖）。

- 扫不了时：可以 **从相册选二维码**，或展开「手动粘贴分享码」把对方屏幕上的码文本粘进来。
- 相机权限：只在扫二维码时请求；拒绝后仍可用相册/手动粘贴。
- 分享内容包含：**邮箱、用户名、密码、申请号/学号**；**不含备注**。
- 最后一步的「密码码」是一次性对话框状态；关闭对话框后本次会话失效，再扫旧码无法再解出内容。

### 密码学与防中间人

- 每轮分享生成随机 128 位 `sid` 和两台手机的临时 **ECDH P-256** 密钥对。
- 双方用 ECDH 得到共享秘密 → **HKDF-SHA256**（盐含 `sid`，info 绑定 sent/received 两个公钥）→ **AES-256-GCM** 会话密钥。
- 密码正文只在第 3 个二维码（C）里，用 AES-256-GCM 加密；AAD 绑定 `sid` + 两个公钥；GCM 校验失败直接拒收。
- 8 位安全码 = 对 `sid + 发送方公钥 + 接收方公钥` 的 SHA-256 摘要取数字。它是防中间人替换二维码的**人工核对步骤**：如果中间人分别替换两台手机看到的二维码，双方显示的安全码会不同（巧合相同概率约 1/10^8）。
- 第 2 个二维码只含临时公钥，不含密码；第 3 个二维码即使被旁边的人拍到，没有接收方的临时私钥（只在该台手机内存里）也不能解密。
- 分享码不包含你的主密码、长期密钥或备份密码。关闭对话框清除会话内存。
- 主要边界：**如果双方没有核对安全码、或直接忽略不一致提示，就可能被中间人攻击**。所以第 3 步的核对不能省。

## 六、安全边界（全局）

- 主密码不会保存/上传；忘记主密码无法找回（只能清空本机数据重设）。
- 8 分钟无操作自动锁定；重新打开 App 也要解锁。
- 页面不向第三方发送账号数据；只有你点「打开登录」后才会加载对应学校网站。
- 数据只在当前手机的 App 里；不跨设备同步；卸载 App、清除 App 数据或在系统里“清除数据”会删掉保险箱 —— 请定期「导出加密备份」。
- APK 本身**不含任何账号数据**（账号只在安装后由你输入，用主密码加密）。
- 这是本地自签名 APK，不是应用商店版本；以后更新要用同一张签名证书（`android/keystore/applyvault-release.jks`），所以不要删除该文件。
- 没有加禁止截屏（FLAG_SECURE）；如在意，请避免把解锁后的页面留在系统最近任务里。
- 扫描分享时相机画面会不会被其他 App 看到？ App 没有录屏/上传；相机画面只在 WebView 内存里用于本地 jsQR 解码。

## 七、测试记录（2026-12-25）

| 测试 | 结果 |
|---|---|
| Android 14 模拟器安装、启动、34 个卡片 | ✅ |
| **全量 34 个「打开登录」入口** | ✅ 最终 34/34 有内容；5 个链接已修（College Board / UCLA / UNC / UVA / UCL）。逐校结果见 `LOGIN-TEST.md` |
| 1.1.0 最终全量复测 | ✅ 34/34 loaded，0 suspicious，0 challenge（UVA 等 Cloudflare 约 22 秒后通过） |
| **Chrome CSV 导入（1.2.0）** | ✅ 含引号 / 换行的 5 列 CSV 可解析；匹配 4 所学校、忽略 1 条 Google；username 写入用户名、邮箱自动推断、note 写入备注；已有学校默认不勾，勾选后经确认才覆盖；在 headless Chrome 和 Android 14 WebView 113 均通过 |
| 设置主密码 → 保存假账号 → localStorage 无明文 | ✅（只有 salt/iv/ct） |
| UC Application 登录页（含自动点出 Sign in 弹层）自动填 | ✅ 字段值匹配，页面内可见 |
| Common App `/login` 自动填 | ✅ 字段值匹配，页面内可见 |
| KCL King's Apply 自动填 | ✅（加入了 Sectigo Public Server Authentication Root R46） |
| 保险箱锁定时点「打开登录」：不填 | ✅ 邮箱/密码框保持空 |
| 导出加密备份（SAF）→ 导入覆盖（原生确认框）→ 重新解锁 | ✅ 3 条数据恢复 |
| 重启 App：先锁定，数据还在；再解锁 | ✅ |
| **扫码分享协议（两个页面 A→B→C、安全码一致、解密后字段一致、保存成功）** | ✅ 用两个独立 Chrome 上下文模拟两台手机完成 |
| **分享二维码可解码** | ✅ 生成的 SVG 用 jsQR 解码回来 = 邀请码 A |
| **篡改密码码 C 的密文** | ✅ 报「解密校验失败」，不进入预览 |
| **相机权限弹窗 + 相机预览（真触摸触发）** | ✅ 出现 Android 相机权限弹窗；授予后 WebView `.videoWidth=960 .videoHeight=1280` |
| 模拟器里用摄像头识别真实二维码 | ⚠️ 虚拟摄像头拍不到另一块屏幕，未做；已用「SVG→jsQR」和「手动粘贴分享码」两条路径验证 |
| logcat 无测试邮箱/密码明文 | ✅ |
| 旧的 `myapplication.ucla.edu` / `myuva.virginia.edu` | ✅ 已确认无 DNS，替换入口 |

截图在 `screenshots/`：1.0.0 的主界面/自动填/导入；`share-scanner.png`、`share-camera-permission.png` 是 1.1.0 的扫码界面和相机权限弹窗；`retest-ucl.png`、`retest-uva.png` 是修复后的登录页。逐校结果和修复记录见 `LOGIN-TEST.md`。

## 八、代码与重新构建

- `src/io/github/jeremywang01/applyvault/MainActivity.java`：保险箱 WebView（`https://appassets.androidplatform.net/index.html` 由 shouldInterceptRequest 从 assets 返回）、桥接（openLogin / copyText / exportBackup）、文件选择、确认框、相机权限桥接。
- `src/io/github/jeremywang01/applyvault/BrowserActivity.java`：内置浏览器、地址栏、白名单、自动填注入、重填、↗ 系统浏览器。
- `assets/index.html`：网页版页面 + Android 适配（识别 `window.AndroidVault`）；含二维码分享状态机、Chrome CSV 导入。
- `assets/autofill.js`：三所学校的精确 selector 和 500ms 轮询（最多 20s）。
- `assets/qrcode.js`（qrcode-generator，MIT）+ `assets/jsQR.js`（jsQR，Apache-2.0）：本地 QR 生成/解码；无网络依赖。
- `res/xml/network_security_config.xml` + `res/raw/sectigo_public_server_auth_root_r46.pem` + `res/raw/sectigo_public_server_auth_ca_ov_r36.pem`：Sectigo 公共 CA（KCL / UCL evision）。
- 构建（不需要 Gradle）：
  ```bash
  cd android
  ./build.sh release   # 生成 dist/ApplyVault-1.2.0.apk
  ./build.sh debug     # 生成带 android:debuggable 的调试包
  ```
  需要 `ANDROID_HOME`、build-tools 36、platform android-34、JDK；`javac` 以 `-source 8 -target 8` 编译。
- 签名密钥：`keystore/applyvault-release.jks`（密码在 `keystore/applyvault-release.pass`，权限 600）。**不要把 keystore 和密码放到公开仓库/聊天里。**
- 签名证书 SHA-256：`3C:89:99:36:64:51:79:8B:4A:92:A2:B9:FC:8B:55:0E:BC:4F:68:C0:41:C3:75:A7:20:8C:0F:8A:B3:CA:D7:BE`
- APK SHA-256：见本文件开头（`android/dist` 与根目录 `ApplyVault-Android-1.2.0.apk` 相同）。
