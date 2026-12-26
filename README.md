# 申请账号保险箱 · School Login Vault

## 在线地址（已部署）

- **应用**：https://jeremywang01.github.io/apply-vault/
- **源码**：https://github.com/JeremyWang01/apply-vault
- 页面源码公开、不含任何账号数据；账号只存在手机/电脑浏览器本地，用你的主密码加密。

一个**单页、离线、可安装到手机**的申请账号看板：香港 / 美国 / 英国 学校的登录入口，加上加密保存的邮箱、用户名、密码、申请号、备注。

> 所有账号数据只存在**当前设备、当前浏览器**的 localStorage 里，用主密码加密（AES-256-GCM，PBKDF2-SHA256 210,000 次）。页面不联网、不上传。

## Android APK 版（HarmonyOS 7 / 卓易通）

最新 **1.6.0**（2026-12-26）：

- **网盘下载**：https://cs.axcloud.net/s/6gsQwMfE4go3Ttn · 文件 `ApplyVault-Android-1.6.0.apk`（186,004 字节，SHA-256 `ec620e0a317869efbdf90e8c9bc5cd71ae28957f6f906e7ebb7ce08d75ec0601`）
- **1.6.0：APK 和更新清单已从公开 GitHub 仓库 / Releases 撤下。** 应用内 OTA 改从 `cs.axcloud.net` 的 `ApplyVault` 网盘目录下载；1.5.0 及更早版本请手动安装一次 1.6.0，之后可继续在 App 内更新。
- **指纹 / 人脸快速解锁（1.5.0 新增）**：解锁后在保险箱里启用；调用系统强生物识别（指纹 + 系统开放给 APK 的 3D 人脸），用 Android Keystore 包裹保险箱密钥。主密码仍可随时解锁，取消生物识别就回到密码框。说明见 [`android/BIOMETRIC.md`](android/BIOMETRIC.md)
- **应用内 OTA 更新（1.4.0 新增）**：右上角「检查更新」或启动后最多每天自动检查；从网盘读取版本、下载 APK、校验 SHA-256、包名、versionCode 与本机同签名后交给系统安装器。不会静默安装；需要一次「安装未知应用」授权。详见 [`android/OTA.md`](android/OTA.md)
- **全部 34 个入口都接入通用自动填**（实测 24 个直接填好，另有 1 个两步、1 个等你选登录方式）：内置浏览器用标签、ARIA、autocomplete、表单上下文来识别邮箱/用户名/申请号/密码，**不写每校 XPath 或 CSS selector**；改 class/id/包装层后仍能读。不会自动提交
- 入口页会尝试打开可见的 Sign in / Login / My Status；多个登录方式（如 UCL 的三种身份）由你选。页面需要验证码 / 2FA / 手动选择时不会绕过
- 新增「补充登录信息」（字段名 = 值），用于出生城市、HKID 等额外登录问题；旧记录不用迁移
- 保留 **Chrome 密码 CSV 导入**、**面对面扫码分享**（ECDH P-256 + HKDF-SHA256 + AES-256-GCM，全程本地）
- 34 个登录入口已全量实测；早期修复的 College Board / UCLA / UNC / UVA / UCL 链接仍有效（详见 `android/LOGIN-TEST.md`，源码参考见 `android/AUTOFILL.md`）
- 安装：传到手机 → 卓易通 → 我的 → 文件互传 → 选择 APK
- 完整说明 / 测试记录 / 安全边界：[`android/README.md`](android/README.md)
- 旧网页版数据不会自动进 APK：在网页版「导出加密备份」→ 传 JSON 到手机 → APK 里「导入备份」→ 输入旧主密码

## 文件

| 文件 | 作用 |
|---|---|
| `index.html` | 整个应用（HTML + CSS + JS 都在里面） |
| `manifest.webmanifest` | PWA 安装信息 |
| `sw.js` | Service Worker（离线缓存） |
| `icon-192.png` / `icon-512.png` / `apple-touch-icon.png` | 图标 |
| `README.md` | 本文件 |
| `android-update.json` | 最新版 OTA 清单（APK 本体在网盘，不提交到 GitHub） |

## 怎么用（电脑）

1. 双击 `index.html` 用 Chrome / Edge 打开（`file://` 下也可用；若浏览器提示 WebCrypto 不可用，用下面的本地服务器方式）。
2. 右上角「**设置主密码**」→ 设一个至少 10 个字符的主密码（建议一整句只有你知道的话）。
3. 点开学校卡片 → 先用「打开登录 ↗」；解锁后可填 用户名 / 邮箱 / 密码 / 申请号 → **自动保存**（约 0.6 秒）。
4. 手机上：用「复制邮箱」「复制密码」→「打开登录」→ 粘贴。

**主密码不会被保存，也没有后门。忘记主密码 = 数据读不出来**；只能清空后重设。请记牢或写在实体纸上。

## 本地运行（测试用）

```bash
cd 申请账号保险箱
python3 -m http.server 8080
# 浏览器打开 http://localhost:8080/
```

`localhost` 属于 secure context，WebCrypto 和 Service Worker 都能用。手机通过电脑局域网 IP 用 `http://192.168.x.x:8080` 时，部分浏览器会禁用 WebCrypto —— 建议用下面的 HTTPS 部署。

## 手机安装（PWA）

推荐用 **HTTPS 静态托管**：

1. 把整个 `申请账号保险箱/` 文件夹上传到 GitHub Pages、Cloudflare Pages、Netlify 等。
2. 手机浏览器打开 HTTPS 地址：
   - **Android Chrome**：菜单 →「安装应用 / 添加到主屏幕」；
   - **iPhone Safari**：底部分享 →「添加到主屏幕」。
3. 首次打开后用同一个主密码；数据在手机浏览器里独立保存（**不会**自动与电脑同步）。
4. 换手机 / 重装前：在「保险箱」里导出**加密备份 JSON**，在新设备「导入备份」+ 同一主密码。

> 直接双击 `index.html`（file://）也能用，但 PWA 安装与 Service Worker 只在 HTTPS / localhost 下生效。

## 功能

- **抽屉式学校列表**：`<details>` 卡片，点击展开；支持「全部展开 / 全部收起」、区域标签（香港 / 美国 / 英国 / 通用）、搜索。
- **申请入口链接**：香港 5 所、美国 UC 六校区 + 非 UC 9 所、英国 8 所，以及 UC Application / Common App / Coalition / UCAS Hub / College Board / ETS。
- **加密保险箱**：主密码 → PBKDF2-SHA256 → AES-256-GCM；localStorage 里只有 salt/iv/ciphertext，无明文。
- **自动保存**：输入 0.6 秒后自动加密保存；有未保存更改时关闭页面会提示。
- **自动锁定**：8 分钟无操作自动锁定；可手动锁定；刷新 / 重开页面需要重新输入主密码。
- **一键复制**：复制邮箱、复制密码、显示/隐藏密码（`navigator.clipboard`，失败时降级 `execCommand`）。
- **加密备份**：导出 JSON（仍是密文）；导入时需同一主密码解锁。
- **PWA**：manifest + Service Worker，可离线使用、安装到主屏幕。
- **修改主密码 / 清空本机数据**。

## 安全边界（务必读）

| 事项 | 说明 |
|---|---|
| 存储位置 | 只在本机浏览器 localStorage；不会同步到电脑/手机之间，也不会发到服务器 |
| 主密码 | 不保存、不上传；忘记无法找回（没有重置后门） |
| 设备安全 | 解锁后数据在内存中；同一浏览器其他脚本理论上可读（本页已用 CSP 禁止外部资源） |
| 清缓存 | 清浏览器数据 / 重装浏览器会丢保险箱，请导加密备份 |
| 浏览器自动填充 | **网页无法跨站写入其他网站登录框**（同源安全限制）。本页提供一键复制；真正自动填充需把同一账号存进 Chrome / Safari 的密码管理器 |
| 更强方案 | 1Password / Bitwarden / Apple 密码 / Chrome 密码管理器；本页可只放登录链接与备注，密码交给密码管理器 |

## 隐私

- 页面不加载任何外部脚本、字体、图片或统计代码；CSP 设为 `default-src 'none'`、`connect-src 'none'`。
- 学校列表与链接为静态数据；你的账号数据不会离开本机。
