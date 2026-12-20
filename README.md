# 芥子 · Jiezi (v1.0.0)

> 芥子纳须弥。一座莲台里悬着你脚下的这片世界；而你，也正被外面的某个人低头看着。

**Minecraft 1.21.1 Fabric** 模组，以单一自相似坐标法则（`SCALE = 64`、`PIVOT = 0.72`、`RADIUS = 92`）在主世界原生渲染管线中无缝注入：
- **1:64 实时同步微缩浮岛**（并递归嵌套 1:64 内莲与 1:4096 二级微缩）；
- **64:1 时间延迟外部巨世界与天穹巨人**（初见延迟 74 ticks，回头撞见 3.7 秒前低头凝视莲心的自己）；
- **100% 程序化生成的 PBR 莲台与物理建模音频**；
- **独立 `auto` sourceSet 热重载实机自动化验收测试 Mod**；
- 同仓附带单文件零依赖 **WebGL 2 + Web Audio 天文雨钟《听雨仪》**（[`tingyuyi/听雨仪.html`](./tingyuyi/听雨仪.html)）。

- 深度架构解析与规范文档：[`TCeramic/docs`](https://github.com/TCeramic/docs)
- 姊妹项目（《悬剑》）：[`TCeramic/xuanjian`](https://github.com/TCeramic/xuanjian)
- 玩家初见指南：[`初见指南.md`](./初见指南.md)

## 程序化 PBR 莲台离线预览（Blender Cycles）

| 质检总览表 | 盛开态特写 |
| :---: | :---: |
| ![质检总览](芥子-源码/art/prev/sheet.png) | ![盛开态](芥子-源码/art/prev/open.png) |

## 核心玩法与双向法则

唯一法则：**你对小世界做的事，会发生在大世界里。**

| 手上 | 动作 | 微缩与大世界双向效果 |
| :--- | :--- | :--- |
| 空手 | 点按左/右键 | 46 ticks 后，64 倍巨指自天穹落下拍击真实坐标并掀起气浪 |
| 空手 | 按住右键瞄准生灵 | 双指钳从天空探下实时拎起真实生物，松手赋予 200 ticks 缓降保护 |
| 任意物品/方块 | 对小世界右键 | 58 ticks 后 64 倍巨型造物从天而降砸落地面；空手右键可取回 |
| 水桶 | 对小世界右键 | 倾倒动作触发大世界与微缩世界同步降雨 150 秒 |
| 火把/光源 | 夜里靠近莲台 | 化为夜空中「第二轮太阳」照亮巨人的脸，将夜色推向温暖黎明 |
| 任意 | 潜行 + 右键 | 对数变焦穿过 `mist.fsh` 云雾隧道进入小世界，升起 190 格高 `GoldenThread` |
| 任意 | 右键金线 | 沿金线飞返莲台边缘 |

## 目录结构

```text
jiezi/
├── 芥子-源码/
│   ├── src/main/       # 模组主源码（33 Java、16 GLSL、10 Mixin、AccessWidener、6 .jzm、PBR PNG、21 .ogg）
│   ├── src/auto/       # 开发专用热重载自动化验收 Mod（Auto.java，不打入正式 JAR）
│   └── art/            # Blender 5.3 莲台脚本、PBR 纹理合成、音频合成、jiezi.blend、prev/ 渲染图与 wav/ 源音频
├── releases/
│   └── jiezi-mc1.21.1-fabric-1.0.0.jar   # 约 18.1 MB，已内置 Fabric API（Jar-in-Jar）
├── tingyuyi/
│   └── 听雨仪.html      # 163 KB 单文件零依赖 WebGL 2 + Web Audio 黄铜天文雨钟
├── 初见指南.md          # 玩家初见指南
├── LICENSE             # MIT + NO CLAUDE License (MITNC-1.0)
└── README.md
```

## 构建与运行

需要 **JDK 21**、**Fabric Loom 1.8.13** 与 **Gradle**（本仓库源码未附带 `gradlew`）：

```bash
cd 芥子-源码
gradle build
# 启动带 Auto.java 热重载脚本验收的客户端：
gradle runClient -Djiezi.auto=auto.txt
```

直接游玩时，将 `releases/jiezi-mc1.21.1-fabric-1.0.0.jar` 放入 Minecraft 1.21.1 + Fabric Loader ≥ 0.16.10 的 `mods/` 文件夹即可（无需另装 Fabric API）。

> 完整渲染管线、全部 10 个 Mixin 与 8 条 AccessWidener 表、`.jzm` 字节格式、程序化美术/音频算法及 `Auto.java` 27 条脚本指令参考见 [`TCeramic/docs`](https://github.com/TCeramic/docs)。

## 开源协议与第三方声明

- 本仓库采用 **MIT + NO CLAUDE License (`MITNC-1.0`)**（`SPDX-License-Identifier: LicenseRef-MITNC-1.0`），全文见 [`LICENSE`](./LICENSE)。
- `releases/jiezi-mc1.21.1-fabric-1.0.0.jar` 内部以 Jar-in-Jar 方式嵌入了 `fabric-api-0.116.19+1.21.1.jar`，该依赖遵循 **Apache License 2.0**。
