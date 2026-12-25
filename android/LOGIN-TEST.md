# 34 个登录入口全量测试（2026-12-25）

环境：Android 14 模拟器（arm64）+ Android System WebView 113.0.5672.136，APK 1.0.0 → 修复后 1.1.0
方法：在 App 的「打开登录」入口真实点击，进内置浏览器；记录最终 URL、页面标题、密码框/用户名框、页面文字、截图。**没有输入真实账号，也没有点各校的登录提交按钮**（没拿到凭证，也不应该拿真实账号做测试登录）。

## v1.3.0 通用自动填实测（最终，2026-12-25）

> 1.3.1 只修正「页面还在加载就说没找到登录框」的提示时机，识别规则和下方 34 校结果不变；33 个 Chrome 回归用例通过。

环境：Android 14 模拟器（arm64）+ Android System WebView 113.0.5672.136，最终 1.3.0 代码（1.3.1 的识别器相同）。34 所学校各用独立假账号（`avuser-<id>` / `av-<id>@example.com` / `AvPass-<id>-2027` / `AV-<id>-123`）。每校都从 App 的「打开登录」进入；用 WebView DevTools 看 `window.__avFillState`，并读输入框实际值确认填进去了什么。**没有提交任何学校登录表单，也没有使用真实账号。** 默认等 30 秒；PolyU/CityU/CUHK 的长加载另留更长时间。

**最终结果（24 个填到，8 个入口页/不可用，1 个只填第一步，1 个等用户选登录方式）：**

- **已自动填（24）**：UC Application、Common App、Coalition/Scoir、ETS、HKU、HKUST、UC Berkeley、UCLA、UCSD、UC Davis、UC Irvine、UCSB、NYU、Northeastern、UIUC、UMich、UNC、USC、KCL、Manchester、Edinburgh、Warwick、WashU、PolyU。
  - 邮箱 + 密码：UC Application、Common App、Coalition、UC Berkeley、UCLA、UCSD、UCSB、NYU、Northeastern、UMich、UNC、KCL、WashU、Edinburgh、PolyU。
  - 用户名 + 密码：ETS、HKU、HKUST、UC Davis、UC Irvine、UIUC、USC、Manchester。
  - 申请号 + 密码：Warwick（`extra` = Warwick University ID）。
- **两步：第一步已填（1）**：College Board — 先在 Okta 填好邮箱，等用户点下一步后出现密码框再继续；不会自动点。
- **停在登录方式选择（1）**：UCL Portico 有 Staff / UCAS and DfE Applicants / Clearing 三个按钮，App 不替用户猜身份。**手动点选「UCAS and DfE Applicants Login」后**，跳转到 Azure B2C，`Personal email address` + `Password` 两个框都能自动填（定向复测通过）。这也验证了 UCL 的 `uclb2cprod.b2clogin.com` 域名允许。
- **入口页/说明页没有可识别的登录框（7）**：CUHK、CityU、UF、UVA、Durham、Bristol、LSE。
  - 这些官方入口没有 Sign in / Login / My Status 之类可直接点的入口，或链接只叫 Campus Freshmen / All Other Applications（UF）等不能确认的申请类别，所以没有乱点。
  - **LSE 本来没有 Applicant Portal**，只用 UCAS Hub；UVA 的 MyUVA 链接只在申请后的邮件里。
  - UF 页上的「VISIT & EVENTS」链接错把 aria-label 写成 “Check Status Link”；现在可见文字优先，已不再被误导点走。仍要用户自己点 Campus Freshmen 或 All Other Applications。
- **当前站点不可用（1）**：UCAS 登录页本次显示 “UCAS services temporarily unavailable”；地址已到 `accounts.ucas.com/account/login`，但没有输入框可填。

**加载慢的说明**：

- PolyU 的 HTML 在 `load` 不完成时也会出现；实测自动打开 Login → 填邮箱+密码成功，但本次等到了约 111 秒（另一次约 55 秒）。WebView 没有超时断掉，只是页面资源很慢。
- CityU 等完 50 秒仍没有登录链接/输入框；CUHK 等 45 秒仍只有介绍和 Apply 类页面。
- 结果表是按「最后一次全量 + UCI、ETS、WashU、Edinburgh 等修正后的定向复测」合并；成功只代表输入框里出现了正确的假值，**没有验证学校服务器接受这些假凭据**。

**1.1.0 最终全量复测：34/34 loaded，0 个 suspicious / challenge**（已把 UVA 的 Cloudflare 等待时间延长到约 22 秒；UCL 加入中间证书后也通过）。1.1.0 首轮全量复测中段因本机同时出现第二台模拟器导致测试脚本的 adb 无 serial 报错，已只针对后半段重跑并确认 34 条 id 不重复、标题对应正确。

## 结论

- **34/34 个入口最终都能打开显示内容**；其中修复了 5 个失效/被拦的入口（见下）。
- 13 个入口一打开就是「邮箱/用户名 + 密码」直接可见的登录表单；4 个是 DOM 里有密码框但先要点弹层/登录方式：UC Application（Sign in 弹层）、UCLA、UCL、PolyU；College Board 先到 Okta 的邮箱第一步；其余 16 个是官方入口页/说明页，要继续在页内点 Apply / Sign In / My Status 等。
- 7 个页面较特别：HKUST、CityU、PolyU 在 30 秒内 `load` 事件没有 complete（页面有长期资源连接），但**内容已可见**；UVA 先过 Cloudflare 验证（约 22 秒）后才显示官方招生页。
- LSE 本来就没有 Applicant Portal（走 UCAS Hub，已知）；UVA 的 MyUVA 链接只在申请后的邮件里。这两个不是「打不开」。

## 修复的 5 个入口

| 学校 | 旧链接问题 | 新链接 | 复测 |
|---|---|---|---|
| College Board | `account.collegeboard.org/login` 返回 *Page Not Found!* | `https://account.collegeboard.org/login/login?appId=292&DURL=https://www.collegeboard.org/`（官网右上角 Sign In 实际链接） | ✅ 跳到 Okta「Collegeboard - Sign In」→ 先填 Email Address |
| UCLA | `myapplication.ucla.edu` 已无 DNS | `https://bruins.admission.ucla.edu/myApplication` | ✅ 标题「UCLA myApplication Status」 |
| UNC | `my.unc.edu` 是学生门户，不是申请门户 | `https://mycarolina.unc.edu/status` | ✅ 标题「Login」；MyCarolina，邮箱 + 密码 |
| UCL | 旧 `www.ucl.ac.uk/portico` 被 Cloudflare 403；新系统在 evision | `https://evision.ucl.ac.uk/urd/sits.urd/run/siw_lgn` | ✅ 标题「Portico Login」；另需要把 Sectigo OV R36 中间证书加入 App 信任配置（evision 只发叶子证书） |
| UVA | `myuva.virginia.edu` 已无 DNS（无 A 记录） | 改成官方招生页 `https://admission.virginia.edu/`；并在备注写明 MyUVA 链接在申请后邮件中 | ✅ 在 Cloudflare 验证约 22 秒后显示官方页；实际 MyUVA 入口需邮件里的链接 |

## 逐校结果

「结果」列：✅ = 打开后有明确登录入口/登录页；🔎 = 官方信息或入口页，需再点一下；⚠️ = 加载慢或特殊链接，见备注。

| # | 学校/系统 | 结果 | 打开后看到（2026-12-25） |
|---:|---|---|---|
| 1 | UC Application | ✅ 弹层 | 标题 UC application；「Sign in」弹层里有 email + password（2 个密码控件都在 DOM，需点开弹层；自动填试点会点开） |
| 2 | Common App | ✅ 直接登录 | 标题 Login | Common App；Email + Password 可见 |
| 3 | Coalition / Scoir | 🔎 入口页 | 首页有 Apply Coalition、Member Portal Login 等 |
| 4 | UCAS Hub | 🔎 入口页 | UCAS 首页；有 Applying / Track your application 等导航 |
| 5 | College Board | ✅ 邮箱第一步 | 修正后：Collegeboard - Sign In（Okta）→ 先 Email Address → 下一步密码 |
| 6 | ETS TOEFL | 🔎 入口页 | TOEFL 首页，顶部有 SIGN IN |
| 7 | 香港大学 HKU | ✅ 直接登录 | Login | Application for Admission of Undergraduate Students from the Mainland 2027；Login 登入 |
| 8 | 香港科技大学 HKUST | ⚠️ 入口页 | Apply Now | HKUST Undergraduate Admissions；有 LOGIN。30 秒内 load complete 未触发，但内容正常显示 |
| 9 | 香港中文大学 CUHK | 🔎 入口页 | Overview - CUHK Undergraduate Admissions；有 APPLY NOW |
| 10 | 香港城市大学 CityU | ⚠️ 入口页 | CityUHK Undergraduate Admissions: Home；可见 Non-local Applicants (Direct) 等。30 秒内 load complete 未触发但内容正常 |
| 11 | 香港理工大学 PolyU | ⚠️ 登录按钮 | PolyU eAdmission；截图可见 Sign Me Up / Login / JUPAS Login 三个按钮；DOM 有 2 个隐藏密码控件，点 Login 后出现；load 慢。系统提示要用 Chrome（内置浏览器 UA 已按 Chrome 处理） |
| 12 | UC Berkeley | ✅ 直接登录 | Login；LOGIN |
| 13 | UCLA | ✅ 登录页 | UCLA myApplication Status；文字：fall/winter 2027 applicants login below；2 个密码控件在 DOM（当前不直接可见） |
| 14 | UC San Diego | ✅ 直接登录 | Login；密码框可见 |
| 15 | UC Davis | 🔎 入口页 | MyAdmissions | UC Davis；有 Apply / After You Apply 等，登录入口在页内 |
| 16 | UC Irvine | 🔎 入口页 | Applicant Portal | UCI；页面介绍 Applicant Portal，需再点 |
| 17 | UC Santa Barbara | 🔎 入口页 | Application Management Portal；有 My Status / Log in to your application status portal |
| 18 | NYU | ✅ 直接登录 | Login；Email + Password 可见 |
| 19 | Northeastern | ✅ 直接登录 | Login；Email + Password 可见 |
| 20 | UF | 🔎 入口页 | Check Status - University of Florida；有 CHECK STATUS |
| 21 | UIUC | ✅ 直接登录 | myIllini；标题 myIllini，登录页 |
| 22 | UMich | ✅ 直接登录 | Login；Enrollment Connect Login |
| 23 | UNC | ✅ 直接登录 | 修正后：Login；邮箱 + 密码（MyCarolina） |
| 24 | USC | ✅ 直接登录 | Log In | YouSC；密码框可见 |
| 25 | UVA | ⚠️ 入口页 | 修正后：官方 Undergraduate Admission 页；Cloudflare 验证约 22 秒后通过。MyUVA Applicant Portal 链接在申请后的邮件里，公开页只能进 Apply/说明 |
| 26 | WashU | 🔎 入口页 | Undergraduate Admissions | WashU；有 Applicant Portal / Apply |
| 27 | UCL | ✅ 登录页 | 修正后：Portico Login（evision）；需选 UCAS and DfE Applicants Login；1 个密码控件（在选择登录方式后） |
| 28 | KCL | ✅ 直接登录 | Login - King's Apply；Username + Password 可见 |
| 29 | LSE | 🔎 说明页 | How to apply；LSE 无独立 Applicant Portal，走 UCAS Hub（原设计） |
| 30 | Manchester | ✅ 直接登录 | Web Login Service（Shibboleth）；Password 可见 |
| 31 | Edinburgh | 🔎 入口页 | MyEd Student and Staff Portal；有 Sign In / Login to MyEd |
| 32 | Warwick | ✅ 直接登录 | Log in to the portal；密码框可见 |
| 33 | Durham | 🔎 入口页 | Undergraduate Applicant Portal - Durham University；页面有 Durham portal 入口 |
| 34 | Bristol | 🔎 入口页 | How to apply；官方申请说明页 |

## 测试工具留下的迹象（供复查）

- 页面加载判断用的是 `document.readyState === complete` + 2 秒稳定；对 HKUST/CityU/PolyU 的 `load` 永不 complete 的情况，补看截图/正文确认内容已显示。
- UVA 的 Cloudflare 挑战在首测里 7.6 秒就被记成 403；延长等待后（约 9 秒标题变化、约 22 秒完成）通过。因此不能只看 readyState 瞬时结果。
- UCL evision 只发叶子证书不发中间证书，Android 14 模拟器报 `Trust anchor for certification path not found`；已把 Sectigo Public Server Authentication CA OV R36（由 Sectigo Public Server Authentication Root R46 签发，openssl verify OK）加入 `res/xml/network_security_config.xml` 的 trust-anchors。
- PWA 网页版 `index.html` 的同样 5 个 URL 已同步更新。
- 1.0.0 → 1.1.0：除上述 5 个链接外，增加了面对面扫码分享功能；未改「打开登录」逻辑。
- 1.0.0 全量 34 条结果在 `/tmp/av_all_results.json`；修复后 8 条复测在 `/tmp/av_retest_results.json`（这两份是本地测试临时文件，不在 APK 里）。
