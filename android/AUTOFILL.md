# 登录框识别：参考了什么，实际怎么做

v1.3.0 的自动填不使用每校一条 XPath / CSS 选择器，也不靠固定 `name`、`id` 或 DOM 位置。一个输入框是不是用户名、密码、申请号，来自它**现在显示出来的语义**和所在表单的上下文。网页改 class、换 id、换外层标签之后仍能读页面，靠的就是这一点。

## 参考的公开实现

| 参考 | 实际借鉴 |
|---|---|
| [Chromium `password_form_conversion_utils.cc`](https://chromium.googlesource.com/chromium/src/+/0d65c6eae3acaf664b72888cc5c686c1e1a31bd8/components/autofill/content/renderer/password_form_conversion_utils.cc) | 可信度分层：显式 `autocomplete` 优先；没有时看 HTML 语义，再退到“密码框之前最近的文本输入”；单用 `type=password` 不是全部依据；把宽泛的文本输入仅当兜底。 |
| [Firefox `LoginManagerChild.sys.mjs`](https://searchfox.org/firefox-main/source/toolkit/components/passwordmgr/LoginManagerChild.sys.mjs) | 从第一个密码框往前找一个像用户名的字段，其次接受邮件样式字段，最后才接受前面的普通文本；用户名单独一步必须先排除密码框存在的情况，并要求“只有一个兼容输入且表单本身像登录”。 |
| [Firefox `LoginHelperDOM.sys.mjs`](https://searchfox.org/firefox-main/source/toolkit/components/passwordmgr/shared/LoginHelperDOM.sys.mjs) | 字段属性与标签里的登录/用户名/邮箱关键词；无用户名的表单只在有明确登录迹象时当登录表单，避免把搜索和订阅当账号框。 |
| [Bitwarden PR #23722](https://github.com/bitwarden/clients/pull/23722) | “显示密码”会改变 `type`（password 变 text）；只看类型会把密码框误当用户名。v1.3.0 把显式标签、ARIA、`name` 与 `autocomplete` 一起评分，`type` 只是其中一项。 |
| [KeePassXC-Browser #3026](https://github.com/keepassxreboot/keepassxc-browser/issues/3026) | 单个 text 输入是否用户名的歧义很大，业界把 username-only 检测当作更保守的功能，并另做 Shadow DOM 的输入字段检测。这里也采用保守门槛，并支持 open shadow root 与同源 iframe。 |
| [WHATWG autocomplete 定义](https://html.spec.whatwg.org/multipage/form-control-infrastructure.html#autofill) | 使用 `username`、`email`、`current-password`、`new-password`、`one-time-code` 这些标准 token，而不是自己猜输入框顺序。 |

Chromium 还可以用服务器端字段预测；Firefox 的注册/新密码识别和 Proton Pass 这类产品还会跑 Fathom/ML 模型。这个 App **没有云端服务，也没有引入模型**：所有判断都在当前页本地完成，代价是对完全没有语义线索的表单更保守，好处是离线、可审计、不上传网页内容或凭据。这里不是声称达到 Chrome 的覆盖率。

## 实际规则

1. **找得到控件**：主文档、同源 iframe、open shadow root；只取实际渲染、未禁用/只读、非 `aria-hidden` / `inert` 的输入框。隐藏的注册表单是反例。
2. **读语义**：`autocomplete`；关联的 `label`、`aria-label`、`aria-labelledby`、`aria-describedby`；`placeholder`、`title`；`name`/`id` 和上下文按钮、标题、Forgot password 链接。显式标签和标准 autocomplete 的可信度高于随机 name/id。
3. **分类**：邮箱、用户名、申请号/学号、补充问题、当前密码、新密码、OTP、其他。会拒绝注册、确认/新密码、验证码、搜索、订阅等表单。标签写的是 Application ID 或 City of Birth 时，即使它是 `type=password` 也不按密码填。
4. **配对**：仅在同一 `form`（或共同的可视区域）里，从密码框向前找身份字段；同一表单、邮箱/用户名语义、当前密码标记、Sign in 标题/提交按钮、Forgot password 等迹象加分；两个同等可信的登录表单时不挑一个乱填。
5. **只填该填的**：邮箱框只取邮箱，用户名字段先取用户名，学号/申请号只取“申请号 / 学号”字段，补充问题按字段标签与用户保存的名称匹配。缺值会提示缺什么，不会拿邮箱冒充申请号，不覆盖用户已输入的其他内容。
6. **页面变了还找**：用 MutationObserver、路由事件和定时复查，覆盖延迟弹层、同页两步登录、框架清空并重绘字段。脚本在保存字段值后不发送 `blur`（HKU 的 blur 会把用户名改成大写）。
7. **不自动登录**：只填值，从不提交凭据。没有可见登录框时，才尝试语义明确的 Sign in / Log in / Application Portal Login / My Status 导航入口（排除注册、申请新账号、重置密码等），并用 sessionStorage 限制次数、防循环；UC Application 的 Sign in 弹层、UCLA 的 Application Portal Login 和 HKUST/PolyU 的 Login 链接属于这种入口。入口的可见文字优先于 `aria-label`（UF 的 VISIT & EVENTS 链接错标为 Check Status Link）。如果同一主内容区有多个**不同去处**的登录方式，就停下让用户选：UCL 的 Staff / UCAS and DfE / Clearing 三个按钮就是这种页面；Edinburgh 两个文字不同但 href 相同的入口会去重后自动走。点击没反应（晚绑定的 onClick）会在冷却后重试，仍最多 3 次。用户一有真实操作就不再自动点入口。
8. **域名边界**：只有该学校的 HTTPS 允许域名（含审计中确认的登录 SSO 主机）才注入。自动填的域名名单与 Chrome CSV 导入的 `CHROME_DOMAINS` 分开；名单不放 `okta.com` 之类的共享厂商域名。
9. **补充登录信息**：保险箱记录新增可选“字段名 = 值”列表，用来填 City of Birth、HKID 等既不是用户名也不是密码的字段。按标签匹配，不按学校写死字段位置。旧记录不用迁移；分享二维码也会带上这部分。
10. **慢加载不误报**：`document.readyState === "loading"` 时，6 秒后只提示「页面还在加载，继续识别」，不报「没找到登录框」。只有文档真正结束加载并稳定 8 秒后，才会给出 notfound 提示；页面出现登录表单后仍会继续自动识别（脚本最多观察 10 分钟）。

## 不保证的部分

验证码 / 2FA / 申请人类别选择 / 邮件里的 Magic Link 仍要本人完成；学校若把输入框做成完全无标签的绘图控件，或登录表单只在关闭的 Shadow DOM / 跨域 iframe 里，当前不改用站点选择器去猜。审计和回归结果见 [LOGIN-TEST.md](LOGIN-TEST.md) 和 [tests/README.md](tests/README.md)。
