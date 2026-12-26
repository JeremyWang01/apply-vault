# 应用内更新（OTA）

Android 版从 1.4.0 起可以在 App 内检查、下载并安装新版本。**从 1.6.0 起，更新源迁到本地化部署的 Nextcloud：`cs.axcloud.net`。APK 和更新清单不再放在公开 GitHub 仓库或 GitHub Releases。**

> **从 1.5.0 及更早版本升级：** 旧版只允许从 GitHub 下载并校验更新。GitHub 上的 APK / Release 撤下后，旧版内置的「检查更新」无法再完成升级。请先到网盘目录手动下载并安装一次 `1.6.0`，之后的更新就可以继续在 App 内完成。已经安装的保险箱数据、主密码和指纹 / 人脸绑定在普通升级中保留。

## 用户会看到什么

1. App 启动约 2 秒后，如果距上次成功检查已满 24 小时，会静默读取网盘目录里的 `android-update.json`；如果有新版，弹出「发现新版本 …」。
2. 右上角「检查更新」按钮可以随时检查；没有新版会显示当前版本；网络失败可重试，或点「打开网盘」。
3. 点「下载并安装」后：
   - 显示下载进度，可取消；
   - 下载完先校验 SHA-256、包名、versionCode 和**当前 App 的签名证书**；
   - 校验通过后打开 Android 系统安装器。第一次通常需要到系统设置里允许「安装未知应用」；授权返回后会继续；
   - 最后一步由系统安装器确认。**不会静默安装、自动重启或绕过系统确认。**

## 更新源与目录

网盘中的 App 目录是 **`ApplyVault`**（Nextcloud 根目录下）。它通过一个只读公开链接分享：

```
https://cs.axcloud.net/s/6gsQwMfE4go3Ttn
```

目录里有：

| 文件 | 作用 |
|---|---|
| `android-update.json` | 当前版本的更新清单 |
| `ApplyVault-Android-1.6.0.apk` | 当前签名的安装包（以后每个版本一个文件） |
| `README.txt` | 这处下载目录的说明 |

固定清单地址：

```
https://cs.axcloud.net/s/6gsQwMfE4go3Ttn/download?path=%2F&files=android-update.json
```

清单字段（1.6.0 的实际例子）：

```json
{
  "versionCode": 8,
  "versionName": "1.6.0",
  "apkUrl": "https://cs.axcloud.net/s/6gsQwMfE4go3Ttn/download?path=%2F&files=ApplyVault-Android-1.6.0.apk",
  "sha256": "ec620e0a317869efbdf90e8c9bc5cd71ae28957f6f906e7ebb7ce08d75ec0601",
  "size": 186004,
  "notes": ["更新说明 1", "更新说明 2"]
}
```

流程：`GET /s/…/download?path=%2F&files=android-update.json`（Nextcloud 返回 303，跳转到同一主机的 `/public.php/dav/files/<token>/…`）→ `versionCode > 当前版本` → 显示更新说明 → 用户点下载 → 下载 APK → 校验 → ContentProvider 授权给系统安装器。

代码：[UpdateManager.java](src/io/github/jeremywang01/applyvault/UpdateManager.java)、
[UpdateFileProvider.java](src/io/github/jeremywang01/applyvault/UpdateFileProvider.java)、
[MainActivity.java](src/io/github/jeremywang01/applyvault/MainActivity.java)、
[AndroidManifest.xml](AndroidManifest.xml)。

## 校验与边界

- 只允许 HTTPS；更新主机只允许 **`cs.axcloud.net`**（1.6.0 不再接受 GitHub 主机）；限制重定向次数和清单大小。Nextcloud 的 303 跳转仍落在同一主机。
- **SHA-256** 和 `size` 必须与清单一致，APK 不能只凭下载 URL 就算完成。
- 用 `PackageManager.getPackageArchiveInfo` 读取 APK：包名必须是 `io.github.jeremywang01.applyvault`，versionCode 必须等于清单，签名证书必须是当前 App 的同一张证书。不匹配就删除、提示并**不打开安装器**。
- 更新 APK 的 SHA-256 来自 HTTPS 网盘清单；签名比对让被篡改 / 错误证书的包无法被安装。二者缺一不可。
- 下载只写到 App 自己的 `cache/ota/update.apk`；`UpdateFileProvider` 不导出，只在安装 Intent 的这一次授权中给系统安装器读权限。
- 需要清单里的 `REQUEST_INSTALL_PACKAGES` 权限；系统的「安装未知应用」开关仍由用户控制。
- Android 上的系统确认不可绕过；本 App 不要求 root、设备所有者或「无操作」权限。
- 更新不覆盖保险箱数据：包名和签名密钥相同，系统按普通升级安装；主密码 / localStorage / Android Keystore 里的指纹绑定不变。
- 公开分享是只读：匿名 PUT 已测返回 403。上传 / 修改仍需要 Nextcloud 账户的 WebDAV 应用密码，不把应用密码写进 App 或仓库。

## 发布新版本

1. 在 `build.sh` 中同时增加 `--version-code`（必须递增）和 `--version-name`。
2. `./build.sh release`，得到 `dist/ApplyVault-<ver>.apk`。**不要把它 commit 或 push 到公开仓库**；仓库的 `.gitignore` 会忽略 APK。
3. 上传到 Nextcloud `/ApplyVault`，文件名沿用 `ApplyVault-Android-<ver>.apk`。用 WebDAV（`$NC_USER`、`$NC_APP_PASSWORD` 从本机环境传入，别写进命令历史外的文件）：

   ```bash
   curl -u "$NC_USER:$NC_APP_PASSWORD" -T dist/ApplyVault-1.6.0.apk \
     "https://cs.axcloud.net/remote.php/dav/files/$NC_USER/ApplyVault/ApplyVault-Android-1.6.0.apk"
   ```

4. 计算实际字节数和 SHA-256，写根目录 `android-update.json`：`versionCode`、`versionName`、`size`、`sha256`；`apkUrl` 用公开分享目录的 `/s/<token>/download?path=%2F&files=<文件名>` 形式（必须以 `.apk` 结尾），`notes` 写更新内容。然后把这份 JSON 上传覆盖 `/ApplyVault/android-update.json`。
5. 用**不带登录信息**的请求检查清单和 APK 都能下载，且清单的 size / sha256 与实际字节一致：

   ```bash
   curl -L 'https://cs.axcloud.net/s/6gsQwMfE4go3Ttn/download?path=%2F&files=android-update.json'
   curl -L 'https://cs.axcloud.net/s/6gsQwMfE4go3Ttn/download?path=%2F&files=ApplyVault-Android-1.6.0.apk' | shasum -a 256
   ```

6. 把更新后的 `android-update.json` 和文档提交到 GitHub（只提交清单和文字，不提交 APK）。App 下次检查时会看到新版。

不要删除或改动这个公开链接；`https://cs.axcloud.net/s/6gsQwMfE4go3Ttn` 和其中文件路径写死在 1.6.0 App 里。如果网盘地址 / 分享 token 变了，需要发一个更新了 URL 的新版本并让用户手动安装。

## 已完成的实测

- **2026-12-25，Android 14 模拟器，v1.4.0 OTA（历史）**：从 versionCode 5 的测试包发现 GitHub Release v1.4.0→下载 174 KB→SHA-256 / 签名 / versionCode 校验→允许安装未知应用→系统安装器 UPDATE→versionCode 6 / 1.4.0。之后「检查更新」显示已是最新。
- **2026-12-26，Android 14 模拟器，v1.5.0 指纹解锁**：详见 [BIOMETRIC.md](BIOMETRIC.md)。已从 1.4.0 在 App 内 OTA 升级到 1.5.0，验证数据与指纹绑定保留、指纹可解锁。
- **2026-12-26，v1.6.0 网盘链接**：不带 Nextcloud 登录信息下载 `android-update.json` 返回 versionCode 8 / 1.6.0，size=186004，sha256=ec620…0601；下载的 APK 与本地 `android/dist/ApplyVault-1.6.0.apk` 字节一致。公开匿名 PUT 返回 403。
- **2026-12-26，Android 14 模拟器，v1.6.0 云 OTA 全流程**：安装临时 versionCode 7 / `1.6.0-cloud-test` 调试包（代码与正式 1.6.0 相同，只把版本号降一）→ 点「检查更新」→ 从 `cs.axcloud.net` 读取清单，显示「发现新版本 1.6.0」→ 下载 → 系统安装器显示 UPDATE → 确认后已安装 versionCode 8 / 1.6.0 → 再点「检查更新」显示「已是最新版本」。模拟器能解析并信任该 HTTPS 域名；测试前用 `appops` 预先授予了安装未知应用权限，所以本次没有重复走设置页授权（该流程在 1.4.0 已测过）。
