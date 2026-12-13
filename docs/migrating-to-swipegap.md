# 从 GKD-SDP 迁移到 SwipeGap

SwipeGap 延续同一个开源项目，但用的是新的 Android 应用 ID：`io.github.wskeei.swipegap`。Android 会把旧版 `li.songe.gkd.sdp` 与 SwipeGap 当成两个应用。保留旧版签名和历史发布不会改变这一点。

1. **不要先卸载旧版。** 在 GKD-SDP 中导出备份，并保存到两个应用都能通过系统文件选择器访问的位置。对于重要的拦截规则、专注规则、锁和申请配置，先记下设置，方便在新应用中重建。
2. 从 [项目 Releases](https://github.com/wskeei/swipegap/releases) 安装带有 `swipegap-v` 前缀的正式 APK。旧版若不提示此更新是预期行为；不要尝试用新 APK 覆盖安装。
3. 在 SwipeGap 中导入旧备份。现有格式迁移部分设置、订阅及其相关配置，**不包含** App/URL 拦截规则、专注规则、使用申请规则或历史、锁和本地快照。新应用不会访问或清除旧应用的本地数据。
4. 核对新应用中的规则、重新授予所需的无障碍、悬浮窗、通知和可选 Shizuku 权限，并重加快捷开关与桌面组件。在启用 SwipeGap 的拦截服务前，关掉旧版的拦截服务，避免两个服务同时处理同一界面。
5. 确认新应用正常并保留需要的旧数据后，再自行决定是否卸载旧版。仍需要旧记录时可以保留旧版，但让它的拦截服务保持关闭。

仓库改名不移动历史 tag，也不替换历史 Release 文件。SwipeGap 使用独立的 `swipegap-update.json`，与旧版的 `update.json` 更新通道隔离。外部自动化可改用 `swipegap://`；原有 `gkd://` 入口为兼容而保留，两版同时安装时旧链接可能弹出应用选择。
