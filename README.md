# BT KeyMouse

一个把 Android 手机变成无线蓝牙键盘 + 鼠标触控板的应用。被控端不需要装任何东西——手机在系统层面注册为蓝牙 HID 设备，电脑、平板、电视都会把它识别成普通蓝牙键鼠。

在 [jqssun/android-bt-remote](https://github.com/jqssun/android-bt-remote)（上游为 [Atharok/BtRemote](https://gitlab.com/Atharok/BtRemote)）基础上改造而来。

## 特点

- **横屏手持布局**：仿实体迷你键盘产品，键盘在左、触控板在右，分隔条可拖动调节比例（自动保存）
- **迷你键盘**：Esc + F1–F8 + 退格 / 数字行 / Tab + QWERTY / Caps + 主行 + Enter / Shift + 下行 + ↑ / Ctrl + Win + Alt + 空格 + AltGr + 方向键
- **触控板**：可一键关闭，单独占满全屏
- **多指手势**，两套方案可在设置里切换：
  - **Windows**：三指左右滑 = 切换应用（Alt+Tab）；三指上滑 = 任务视图；三指下滑 = 显示桌面；四指左右滑 = 切换虚拟桌面；四指轻点 = 通知中心
  - **Android**：三指左右滑 = 最近任务；三指上滑 = 回桌面；三指下滑 = 通知栏；三指轻点 = 返回；四指下滑 = 截图；四指上滑 = 锁屏
  - 双指捏合 = 缩放
- **去除电视遥控器功能**：只保留键盘与鼠标

## 兼容性

| 角色 | 要求 |
|---|---|
| 控制端（本应用） | Android 9.0+，支持蓝牙 |
| 被控端 | Android、Windows、macOS、iOS/iPadOS、Linux、ChromeOS 等所有接受标准蓝牙键鼠的设备 |

## 构建

需要 JDK 17+ 与 Android SDK（compileSdk 36）。

```bash
# 在项目根目录创建 local.properties，指向你的 SDK
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew assembleDefaultRelease
# 产物：app/build/outputs/apk/default/release/app-default-release.apk
```

## 使用

1. 安装后授予蓝牙权限
2. 在系统蓝牙设置里把目标设备与本机配对
3. 打开应用，从列表中选择目标设备连接
4. 连接成功即进入键盘 + 触控板界面

## 已知限制

- 蓝牙 HID 键盘协议只传输**美式布局键码**，无法直接发送中文或 emoji。输入中文的方式与实体蓝牙键盘相同：发送拼音字母键码，由被控端的输入法完成组词。
- 安卓系统没有把任何 HID 用法码映射到「通知栏」，只能通过系统组合键 `Meta+N` 触发（本应用已按此实现）。
- 部分厂商 ROM 对个别 HID 键的处理与 AOSP 不同，手势效果可能因设备而异。

## 许可证

本项目为 GPL-3.0 衍生作品，依据上游 [Atharok/BtRemote](https://gitlab.com/Atharok/BtRemote) 与 [jqssun/android-bt-remote](https://github.com/jqssun/android-bt-remote) 的授权条款发布。详见 [LICENSE](LICENSE)。

按 GPL-3.0 要求，完整源码随二进制一并提供（即本仓库）。
