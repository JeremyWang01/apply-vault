# 申请账号保险箱 · Android APK 版

**版本 1.6.0** · 文件 `ApplyVault-Android-1.6.0.apk` · 186,004 字节
SHA-256：`ec620e0a317869efbdf90e8c9bc5cd71ae28957f6f906e7ebb7ce08d75ec0601`

**网盘目录（下载 / OTA）**：https://cs.axcloud.net/s/6gsQwMfE4go3Ttn

**APK 和更新清单不再放在 GitHub 仓库或 Releases。** 1.5.0 及更早版本需先手动安装一次 1.6.0，之后 App 内更新会自动走这个网盘目录。

- 包名：`io.github.jeremywang01.applyvault`
- 最低 Android 8.0（API 26），targetSdk 34，versionCode 8
- 面向 **HarmonyOS 7 的卓易通**（通过安装本地 APK 使用）
- **测试环境**：Android 14 模拟器 + Android System WebView **113.0.5672.136**。**尚未在 HarmonyOS 7 真机的卓易通里实测**（我这里没有真机）；如页面打不开、WebView 太旧或字体/键盘异常，把截图或「设置 → 关于」的内核版本发我。

> 华为开发者联盟说明：HarmonyOS 7 仍可以用卓易通安装 APK。参考
> [华为开发者联盟 · 卓易通在 HarmonyOS 7](https://developer.huawei.com.cn/consumer/cn/blog/topic/03218497895520054)。

## 一、装到手机

1. 打开网盘目录下载 `ApplyVault-Android-1.6.0.apk`，再传到手机（华为分享、USB、微信文件均可）。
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

## 二、版本更新（1.2.0 → 1.6.0）

| 项目 | 内容 |
|---|---|
| **指纹 / 3D 人脸解锁（1.5.0 新增）** | 首次用主密码解锁后可在保险箱里启用。Android Keystore 的强生物识别密钥包裹保险箱 AES 密钥；每次解锁都要过系统 BiometricPrompt（指纹 / 系统开放的 3D 人脸），不像限时授权。改密码 / 导入 / 清空会清掉旧绑定。详见 [BIOMETRIC.md](BIOMETRIC.md) |
| **OTA 迁到本地化 Nextcloud（1.6.0）** | APK 与更新清单从 GitHub 仓库 / Releases 撤下；新下载和 OTA 目录为 https://cs.axcloud.net/s/6gsQwMfE4go3Ttn 。1.5.0 及更早版本需手动装一次 1.6.0；以后从网盘检查并继续校验 SHA-256 / 包名 / versionCode / 同签名。详见 [OTA.md](OTA.md) |
| **应用内 OTA（1.4.0 新增；1.6.0 改走网盘）** | 顶部「检查更新」或启动后（距上次成功检查满 24 小时）读取 `cs.axcloud.net` 网盘 `ApplyVault` 目录的 `android-update.json`。下载 APK 校验 SHA-256、包名、versionCode 和同签名后，交给系统安装器确认；不会静默安装。发布方式与安全边界见 [OTA.md](OTA.md) |
| **1.3.1 等待修正** | 页面还在 `loading` 时不再说「没找到登录框」。6 秒后显示「页面还在加载，继续识别」；文档真正结束加载并稳定 8 秒后才提示没找到。自动填仍会持续观察（最多 10 分钟） |
| **全部 34 个入口都接入通用自动填** | 不再为三所试点写死 field selector。每所学校打开登录页后，都走同一套语义识别（标签、ARIA、autocomplete、表单上下文），见下节 |
| **改版后仍能找** | 不写 XPath/CSS selector，不靠固定 `id`/`name`。可处理显示密码把 `type` 从 password 改成 text、UC 的 `autocomplete="new-password"`、标签「Email」配 `autocomplete="username"` 等冲突 |
| **登录入口** | 入口页没有登录框时，会点一个明确的 Sign in / Log in / Application Portal Login / My Status 入口（只跟随同一允许域名）；不点 Register / Apply Now / 提交按钮。多个「选择登录方式」（如 UCL 的三种身份）时不替你选 |
| **晚加载 / 弹层** | MutationObserver + 定时复查；CityU、PolyU 的 `load` 事件不完成的问题已处理（PolyU 实测约 55 秒加载完后自动进入并填好） |
| **补充登录信息** | 每条记录新增可选「字段名 = 值」，用于 City of Birth、HKID 等非用户名/密码问题；见中部说明 |
| **修复** | HKU 只填密码没填用户名；College Board 把邮箱步骤填成用户名；CityU / PolyU 没注入；UC 登录密码被 `new-password` 标记挡住；UCL 新走 Azure B2C 域名 |
| **参考与测试** | [AUTOFILL.md](AUTOFILL.md) 列出参考的 Chromium/Firefox/Bitwarden/KeePassXC 做法；[tests/README.md](tests/README.md) 是 33 个可重跑浏览器用例，[LOGIN-TEST.md](LOGIN-TEST.md) 是逐校实测 |
| **之前的 1.2.0 功能** | Chrome 密码 CSV 导入、面对面扫码分享都保留 |

### 自动填怎么用

1. 先在保险箱解锁，点学校卡片 → **打开登录**。未解锁时不会注入账号。
2. 内置浏览器打开后，App 会按当前页面语义判断**邮箱 / 用户名 / 申请号 / 密码**并填入。顶部变绿会显示「✅ 已自动填入：…」。**App 不会自动提交登录**，请核对后自己点。
3. 如果入口页没有登录框，App 会尝试打开页面上的 Sign in / Login / Application Portal Login / My Status 入口。若你看到「页面有多个登录入口」或「验证码/两步验证步骤」，它会停下等你选/操作；你选对了入口或验证码后，出现登录表单时会继续识别。
4. UCL 的 Portico 会先让你选登录方式：选 **UCAS and DfE Applicants Login**（App 不会替你猜身份）。跳到 UCL 的 Azure B2C 后，用**你为该学校保存的邮箱和密码**自动填。
5. 两步页面（如 College Board 先要 Email）：先填已知的邮箱；你点 Next 后，出现密码框时再填密码。填完后点「重填」或右上角 **↗** 可恢复手动。

### 它怎么认字段、哪些不会填

- 证据按可信度综合：原生 `autocomplete`；关联 `label`、`aria-label`、`aria-labelledby`、`aria-describedby`；`placeholder` / `title`；`name` / `id`；同一表单、字段顺序、Sign in 标题 / 按钮 / Forgot password 之类上下文。规则和出处见 [AUTOFILL.md](AUTOFILL.md)。
- 不依赖每校的固定元素路径。改 `id`、改 class、改包装层，只要页面上还保留这些语义线索，仍能识别。
- 明确排除注册、确认密码/新密码、OTP、搜索框、订阅框；密码框的 `type=password` 也只是证据之一。有两个同样可信的登录表单时不会猜。
- 有页面验证码 / 2FA / 申请人身份选择 / 邮件里的 Magic Link 时仍要你操作。
- 如果页面输入框没有任何 label、ARIA、placeholder、autocomplete 或可读上下文（纯图形控件），会保守地不填并提示，不会用站点 selector 去赌。

### 补充登录信息怎么填

解锁后，每张学校卡片多了一个「补充登录信息」文本框，一行一项，写成 `页面字段名 = 值`。例如页面问 `City of Birth`，就写 `City of Birth = 你的出生城市`；需要 HKID 时写 `HKID = …`。保存时和密码一样在主密码加密里；二维码分享也带上它，Chrome CSV 导入不会带。

填入时按页面标签匹配（忽略大小写、空白、标点），不是按学校或第几个输入框写死。这个区域只补充「申请号 / 学号」以外的字段；`extra` 仍用于学号/申请号。

**直接登录会自动保存吗？** 不会。自动填不会捕获你新输入的账号，也不会写回保险箱；要保存请回卡片手动填，或用 Chrome CSV。在系统 Chrome 里登录，本 App 更读不到那些输入。Chrome 自己的「保存密码」是另一套独立存储。

### 指纹 / 人脸快速解锁（1.5.0 新增）

首次设置保险箱后（若系统提供**强生物识别**）会弹出系统的「启用指纹 / 人脸解锁」；也可在解锁后的保险箱面板里点 **启用指纹 / 人脸解锁**。以后点顶部「解锁」会直接验证指纹 / 人脸，成功后打开保险箱，不必每次输入密码。系统验证框仍有「使用主密码」，取消或失败时密码表单保留。

它调用的是 Android 11+ 的系统 `BiometricPrompt`（`BIOMETRIC_STRONG`，每次都要验证），用 Android Keystore 密钥包裹**保险箱 AES 密钥**，不是保存主密码。改主密码、导入备份、清空或关闭按钮都会让旧绑定失效；改密后会再次验证以重新绑定。主密码仍是唯一恢复方式；忘记主密码不能靠指纹 / 人脸找回。**HarmonyOS 7 真机（卓易通）未实测**：系统/容器是否向 APK 开放华为 3D 结构光人脸，由系统决定；App 会按系统的强生物识别能力显示，没有就把入口隐藏。详见 [BIOMETRIC.md](BIOMETRIC.md)。

### 应用内更新（1.4.0 新增；1.6.0 起走网盘）

右上角有 **检查更新**。App 启动约 2 秒后也会自动检查，但最多每天一次；没有新版不打扰。发现新版后可看更新说明、点「下载并安装」、看进度或取消。下载后会校验 SHA-256、包名、versionCode 和**当前 App 的签名证书**；通过后才把文件交给 Android 系统安装器。第一次需要在系统设置里允许「安装未知应用」，最后一步的系统确认无法省略。**不会静默安装。**

从 `cs.axcloud.net` 的只读公开目录 `/ApplyVault` 读取 `android-update.json`，再下载目录里的版本化 APK（公开目录：https://cs.axcloud.net/s/6gsQwMfE4go3Ttn）。1.5.0 及更早版本的内置 OTA 只认 GitHub，GitHub 包撤下后需手动装一次 1.6.0；从 1.6.0 起使用这个网盘更新源。流程、校验和后续版本发布步骤见 [OTA.md](OTA.md)。

### 域名与隐私

- 只有当前主机属于该学校的允许域名（如 `*.hku.hk`、`*.ust.hk`、`*.ucl.ac.uk`；UCL 登录跳转的 `uclb2cprod.b2clogin.com` 也是逐校确认后单独加的）才注入。UCL 的 B2C 域名只对 UCL 生效。
- 自动填域名与「从 Chrome 导入时匹配学校」的域名分开维护；不把 `okta.com` 等共享厂商域名加入。
- 填入只发生在 App 自己的内置浏览器。系统 Chrome、华为浏览器、Safari 不会被填；别把账号密码写到别处。
- 所有值只在当前 WebView 页面内存中使用；不联网、不上传、不写入日志。自动填不会自动保存你在网页里输入的账号，也不会自动提交。
- 实测都用假账号；没有登录提交或访问真实申请账户。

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

**注意：** 本功能从 Android APK 1.2.0 起提供（1.4.0 也保留）；网页版 PWA 尚未加这个按钮。Chrome 自己的密码管理器（手机 / 电脑）与这个 App 的保险箱是两套独立存储，互相不会自动同步；CSV 导入只是把 Chrome 的账号复制过来。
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
- 分享内容包含：**邮箱、用户名、密码、申请号/学号、补充登录信息**；**不含备注**。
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
| **v1.3.x 通用字段识别回归** | ✅ 33/33 headless Chrome DOM 用例：改 id/class、去掉 id、ARIA/placeholder、Shadow DOM、同源 iframe、延迟插入、React 式重渲染清空后重填、两步登录、误导 aria-label、多个登录方式、注册/OTP/搜索等反例 |
| **v1.3.x 34 入口自动填** | ✅ **24** 个已填邮箱/用户名/申请号 + 密码；**1** 个 College Board 先填邮箱第一步；**1** 个 UCL 停在你选登录方式；**7** 个入口页没有可识别登录入口；**1** 个 UCAS 实测时站点维护。逐校明细见 `LOGIN-TEST.md` |
| **v1.4.0 应用内 OTA** | ✅ 在 Android 14 模拟器用 versionCode 5 的 OTA 测试包启动：自动发现 1.4.0 → 下载 → SHA-256/签名校验 → 首次去设置允许「安装未知应用」→ 系统安装器 UPDATE → 已安装 versionCode 6 / 1.4.0。之后点「检查更新」显示「已是最新版本」。更新清单/APK 从 GitHub Releases latest 读取，服务端 size 和 sha256 与实际一致 |
| **v1.5.0 指纹快速解锁** | ✅ Android 14 模拟器 enrolled fingerprint：新保险箱弹出启用系统生物识别 → 模拟指纹 → 锁定后点解锁 → BiometricPrompt → 模拟指纹 → 解锁；强制停止/重启后仍可用；系统里点「使用主密码」可回密码框并解锁；关闭/再次启用、改主密码后重新绑定均通过（详见 BIOMETRIC.md）。并已从 1.4.0 在 App 内 OTA 到 1.5.0，验证保险箱数据与指纹绑定保留、可指纹解锁。真实 3D 人脸 / HarmonyOS 7 真机未测 |
| **v1.6.0 网盘 OTA** | ✅ 2026-12-26：`cs.axcloud.net` 的 `ApplyVault` 只读目录创建完成；匿名 GET 清单与 APK 字节一致，匿名 PUT 返回 403。App 内从网盘检查、下载、校验、系统安装的模拟器测试见 OTA.md |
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
- `assets/autofill.js`：通用语义字段识别（autocomplete、label/ARIA、上下文打分、配对）、MutationObserver、两步登录、登录入口跳转；不包含按学校写的元素 selector。设计与出处见 [AUTOFILL.md](AUTOFILL.md)。
- `tests/autofill-tests.html` + `tests/run-tests.sh`：真实 headless Chrome DOM 的 33 个回归场景（改 id/class、Shadow DOM、iframe、动态插入、反例、重试等）。
- `src/io/github/jeremywang01/applyvault/BiometricUnlockManager.java`：系统 BiometricPrompt（`BIOMETRIC_STRONG` + CryptoObject）+ Android Keystore 包裹的保险箱 AES 密钥；`BIOMETRIC.md` 记录用法、安全边界和实测。
- `src/io/github/jeremywang01/applyvault/UpdateManager.java` + `UpdateFileProvider.java`：应用内 OTA（1.6.0 起从 cs.axcloud.net 公开目录检查、下载、SHA-256/签名校验、系统安装器）；`OTA.md` 记录更新源、安全边界与发布方法。
- `android-update.json`：根目录的当前版本更新清单；发布时也上传到网盘 `/ApplyVault/android-update.json`。
- `assets/qrcode.js`（qrcode-generator，MIT）+ `assets/jsQR.js`（jsQR，Apache-2.0）：本地 QR 生成/解码；无网络依赖。
- `res/xml/network_security_config.xml` + `res/raw/sectigo_public_server_auth_root_r46.pem` + `res/raw/sectigo_public_server_auth_ca_ov_r36.pem`：Sectigo 公共 CA（KCL / UCL evision）。
- 构建（不需要 Gradle）：
  ```bash
  cd android
  ./build.sh release   # 生成 dist/ApplyVault-1.6.0.apk（只上传网盘，不提交 GitHub）
  ./build.sh debug     # 生成带 android:debuggable 的调试包
  ```
  需要 `ANDROID_HOME`、build-tools 36、platform android-34、JDK；`javac` 以 `-source 8 -target 8` 编译。
- 签名密钥：`keystore/applyvault-release.jks`（密码在 `keystore/applyvault-release.pass`，权限 600）。**不要把 keystore 和密码放到公开仓库/聊天里。**
- 签名证书 SHA-256：`3C:89:99:36:64:51:79:8B:4A:92:A2:B9:FC:8B:55:0E:BC:4F:68:C0:41:C3:75:A7:20:8C:0F:8A:B3:CA:D7:BE`
- APK SHA-256：见本文件开头（以网盘 `ApplyVault-Android-1.6.0.apk` 为准，字节数 186,004，sha256 `ec620e0a317869efbdf90e8c9bc5cd71ae28957f6f906e7ebb7ce08d75ec0601`）。
