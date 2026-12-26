# 指纹 / 人脸快速解锁（1.5.0 新增）

主密码仍然是保险箱的唯一恢复方式。1.5.0 增加的是另一条**更快解锁**的路：用这台设备的系统生物识别解开一份已被密码保护过的保险箱密钥。它不保存指纹或人脸图像，也不把主密码发给系统。

## 怎么用

1. 先用主密码解锁保险箱。第一次设置完新保险箱后，如果系统提供可用的**强生物识别**，会弹出系统的「启用指纹 / 人脸解锁」验证框；也可以稍后到保险箱面板点「启用指纹 / 人脸解锁」。
2. 成功后，下一次锁定时点顶部的「解锁」会直接弹出系统指纹 / 人脸验证；也可以输入主密码。验证通过就解锁，不必再输入主密码。
3. 系统验证框底部始终有「使用主密码」。取消验证后，密码表单还在；输错主密码不会丢掉指纹 / 人脸绑定。
4. 在解锁后的保险箱面板里点「关闭指纹 / 人脸解锁」即可移除绑定。
5. 改主密码、导入备份或清空保险箱会让旧绑定失效（改密码后会再验证一次生物识别来重新绑定）。旧版本 / 重装后需要重新启用。

## 安全设计

- `android.hardware.biometrics.BiometricPrompt` 使用 `BIOMETRIC_STRONG`（Class 3）和 `CryptoObject`。**每一次解锁**都必须通过一次生物识别；不是「解锁后一段时间内随便可用」。
- Android Keystore 里有一把 AES-256 密钥；它要求生物识别，设置 `setInvalidatedByBiometricEnrollment(true)`：重新录入或删除指纹 / 人脸后，旧绑定失效。
- 被包裹的是**保险箱的 AES 密钥**（随机、32 字节），不是主密码。包裹结果（密文、GCM IV、对应保险箱盐值）放在 App 私有 SharedPreferences；指纹、人脸模板完全由手机系统保存，App 只得到成功 / 失败。
- 绑定只对产生它的那份保险箱有效：保存的盐值要和当前 `blob.salt` 相同；改主密码后重新加密，旧绑定被删除并重新验证；导入备份、清空保险箱同样清除。
- 没有把生物识别当主密码用：忘记主密码仍然无法恢复保险箱。换手机 / 清除 App 数据后，主密码仍是唯一恢复途径。
- 只在 Android 11（API 30）及以上、`BiometricManager.canAuthenticate(BIOMETRIC_STRONG) == SUCCESS` 时显示入口。低版本 Android 继续用主密码，不会假装支持。

代码：[BiometricUnlockManager.java](src/io/github/jeremywang01/applyvault/BiometricUnlockManager.java)、
[MainActivity.java](src/io/github/jeremywang01/applyvault/MainActivity.java)、[index.html](assets/index.html)。

## 华为指纹 / 3D 结构光人脸

App 向系统请求的是**强生物识别**，不区分厂商：系统启用了哪些强方式（华为 fingerprint，以及系统开放给 APK 的 3D 结构光人脸），系统验证框就显示哪些；Android 的统一 API 没有「非要人脸、不要指纹」的选择器，这是系统决定。系统如果只显示指纹，App 不会也不能绕过系统强行调用人脸。

**尚未在 HarmonyOS 7 真机的卓易通里实测**（当前没有该真机）。Android 14 模拟器可以用模拟指纹测试整条链路，但没有结构光人脸传感器。若卓易通容器没有把 Huawei 的 3D 人脸以 Android Class 3 开放给 APK，系统的 `BiometricManager` 会报没有可用的强生物识别，App 会退回主密码，不会显示一个用不了的人脸按钮。是否需要在卓易通内接入华为私有 LocalAuthentication SDK，需要真机调试后才能确定；当前版本没有引入厂商私有 SDK。

## 已完成的实测（Android 14 模拟器，fingerprint）

- 创建新保险箱后弹出系统「启用指纹 / 人脸解锁」框；模拟指纹通过，`biometricStatus()` 返回 `available=true, enrolled=true`。
- 点「锁定」→ 点「解锁」→ 出现 `BiometricPrompt` → 模拟指纹 → 直接回到「已解锁 · 0 条」，`unlockDialog` 关闭。
- 强制停止并重新打开 App：仍显示已锁定，指纹解锁成功（密钥绑定跨启动保留）。
- 在系统提示里点「使用主密码」→ 密码表单保留，用主密码可正常解锁。
- 用「关闭指纹 / 人脸解锁」关闭后可再次启用；改主密码后旧绑定失效，系统再次要求验证并成功重新绑定；改密后的新密钥可用指纹解锁。
- 未做的设备测试：真实 3D 人脸（模拟器无硬件）、HarmonyOS 7 卓易通容器（无真机）、指纹变更后的系统级失效。

- 另外从已安装的 1.4.0 在 App 内 OTA 升级到 1.5.0（versionCode 7）后，保险箱仍处于已锁定；指纹绑定仍在（enrolled=true），点解锁并模拟指纹后成功打开。说明普通系统覆盖更新保留了 Keystore 绑定和加密数据。
