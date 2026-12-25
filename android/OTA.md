# 应用内更新（OTA，从 1.4.0 起）

Android 版从 1.4.0 起可以从本项目的 **GitHub Releases** 检查、下载并安装新版本。没有接第三方更新 SDK，也没有接 Google Play；只依赖 GitHub 的 HTTPS 发布页和 Android 系统安装器。

> 1.3.1 及更早版本没有 OTA 代码，需要手动安装一次 1.4.0；之后的新版本可由 App 自己下载。

## 用户会看到什么

1. App 启动约 2 秒后，如果距上次成功检查已满 24 小时，会静默读取 GitHub 上的最新 Release；如果有新版，弹出「发现新版本 …」。
2. 右上角多了一个「检查更新」按钮，随时可以手动检查；没有新版会显示当前版本；网络失败可重试或打开 GitHub Releases。
3. 点「下载并安装」后：
   - 显示下载进度，可取消；
   - 下载完先校验 SHA-256、包名、versionCode 和**当前 App 的签名证书**；
   - 校验通过后打开 Android 系统安装器。第一次通常会要求到系统设置里允许「安装未知应用」；授权返回后会继续。
   - 最后一步由系统安装器确认。**不会静默安装、自动重启或绕过系统确认。**

## 更新源与流程

固定地址（读取最新正式 Release 的 `android-update.json` 资产）：

```
https://github.com/JeremyWang01/apply-vault/releases/latest/download/android-update.json
```

清单字段（1.4.0 的例子）：

```json
{
  "versionCode": 6,
  "versionName": "1.4.0",
  "apkUrl": "https://github.com/JeremyWang01/apply-vault/releases/download/v1.4.0/ApplyVault-Android-1.4.0.apk",
  "sha256": "…64 hex…",
  "size": 177812,
  "notes": ["更新说明 1", "更新说明 2"]
}
```

流程：`GET github.com/.../releases/latest/download/android-update.json`（跟随 GitHub 的 HTTPS 重定向）→
`versionCode > 当前版本` → 显示更新说明 → 用户点下载 → 下载 APK → 校验 → ContentProvider 授权给系统安装器。

代码：[UpdateManager.java](src/io/github/jeremywang01/applyvault/UpdateManager.java)、
[UpdateFileProvider.java](src/io/github/jeremywang01/applyvault/UpdateFileProvider.java)、
[MainActivity.java](src/io/github/jeremywang01/applyvault/MainActivity.java)、
[AndroidManifest.xml](AndroidManifest.xml)。

## 校验与边界

- 只允许 HTTPS；更新主机限定 `github.com`、`github.io`、`*.githubusercontent.com`；限制重定向次数和清单大小。
- **SHA-256** 和 `size` 必须与清单一致，APK 不能只凭下载 URL 就算完成。
- 用 `PackageManager.getPackageArchiveInfo` 读取 APK：包名必须是 `io.github.jeremywang01.applyvault`，versionCode 必须等于清单，签名证书必须是当前 App 的同一张证书。不匹配就删除、提示并**不打开安装器**。
- 更新 APK 的 SHA-256 来自 HTTPS GitHub 清单；签名比对让被篡改/错误证书的包无法被安装。二者缺一不可。
- 下载只写到 App 自己的 `cache/ota/update.apk`；`UpdateFileProvider` 不导出，只在安装 Intent 的这一次授权中给系统安装器读权限。
- 需要清单里的 `REQUEST_INSTALL_PACKAGES` 权限；系统的「安装未知应用」开关仍由用户控制。
- Android 上的系统确认不可绕过；本 App 不要求 root、设备所有者或「无操作」权限。
- 更新不覆盖保险箱数据：包名和签名密钥相同，系统按普通升级安装；主密码 / localStorage 不变。

## 发布新版本

1. 在 `build.sh` 中同时增加 `--version-code`（必须递增）和 `--version-name`。
2. `./build.sh release`，把 `dist/ApplyVault-<ver>.apk` 复制到仓库根目录并命名为 `ApplyVault-Android-<ver>.apk`。
3. 计算实际字节数和 SHA-256，写根目录 `android-update.json`：

   ```json
   {
     "versionCode": 7,
     "versionName": "1.4.1",
     "apkUrl": "https://github.com/JeremyWang01/apply-vault/releases/download/v1.4.1/ApplyVault-Android-1.4.1.apk",
     "sha256": "<实际 sha256>",
     "size": 177812,
     "notes": ["更新内容"]
   }
   ```

4. 提交推送，然后用同一份清单和 APK 建 Release（正式发布，不能是 draft/prerelease，否则 `/latest/` 找不到）：

   ```bash
   gh release create v1.4.1 ApplyVault-Android-1.4.1.apk android-update.json \
     --title 'v1.4.1' --notes-file <说明.md> --latest
   ```

5. 用 `curl -L` 检查 `releases/latest/download/android-update.json` 返回的是新版，且其中 sha256 / size 与实际 APK 一致。App 下次检查会看到新版。

注意：`/releases/latest/download/android-update.json` 只跟随「latest」正式 Release；一定要把 `android-update.json` 和 APK 一起上传。没有 Release 时 App 会显示「暂时无法检查更新」，不会误报为最新版。

## 已完成的实测（2026-12-25）

- Android 14 模拟器，从 versionCode 5 的 1.4.0 OTA 测试包自动发现 GitHub Release v1.4.0，显示更新说明，下载（174 KB），通过 SHA-256 / 签名 / versionCode 校验。
- 首次走「去设置」→ 允许本应用安装未知应用 → 返回后系统安装器显示 UPDATE，确认后安装成功（versionCode 6，1.4.0）。
- 随后点「检查更新」显示「已是最新版本」。
- GitHub `releases/latest/download/android-update.json` 可下载；其中 size=177812，sha256 与 release APK 一致。
