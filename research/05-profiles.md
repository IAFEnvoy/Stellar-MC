# 05 · 运行配置与维度观测点

一个存档同时启用一个 profile。profile 把维度 ID 映射到 (`system`、`body`、`phaseOffsetDeg`)，星系负责运动，星体负责半径和自转。换维度只换观察者；同一星系在同一时刻只计算一次。所有玩家固定在对应星体表面纬度 0°，经度由可选的 `phaseOffsetDeg` 指定，默认为 0°，走路、飞行和海拔不改变天文位置，转头仍改变视线。

## 数据包作者入口

以下路径相对于 [示例数据目录](examples/data/stellar/stellar/startup.json) 所在的 stellar/ 子目录。完整路径为 data/<namespace>/stellar/…；第一个 stellar 是命名空间，第二个是资源分类。示例是数据片段，供将来的加载器使用。

- [startup.json](examples/data/stellar/stellar/startup.json)：固定读取 data/stellar/stellar/startup.json 的 defaultProfile。高优先级包可覆盖此文件。首次开服或清除指令覆盖时读取默认选择。
- [profiles/solar.json](examples/data/stellar/stellar/profiles/solar.json)：主世界在地球，末地在月球，二者引用同一个 [sol](examples/data/stellar/stellar/systems/sol.json)。
- [profiles/triple.json](examples/data/stellar/stellar/profiles/triple.json)：主世界和末地分别在 [三体系统](examples/data/stellar/stellar/systems/three.json) 的 a、b 上。它们是发光体，此处仅演示坐标变换。

例如要让主世界也从月球观察，把 solar 的 dimensions.minecraft:overworld 对应值改为：

    {"system":"stellar:sol", "body":"moon", "phaseOffsetDeg":180}

`phaseOffsetDeg` 以度为单位，在天体自转相位上叠加固定偏移。内置太阳系的末地设置为 180°，位于月球朝向地球的一侧。两个维度此时共享月面视角，天气仍各自提取。省略的维度（示例中的下界）完全走原版。按维度注册键匹配，不按维度类型匹配。沿用 03 的限制：天空类型 NONE 无常规天空通道，绑定时报明确错误。维度绑定不创建新维度。

## 加载与切换

服务端以 ResourceManager 读取 stellar/systems 和 stellar/profiles 下的 JSON，去掉目录与扩展名获得 namespace:path；同 ID 按包优先级整文件覆盖，不合并维度表。先用 Codec 解码，再用服务器维度表和星体索引解析引用。拒绝重复键、缺失目标、非法半径、自转参数和 locked 观测者。纯静态星图允许省略 body，仅限全部条目 locked；方向已在地平坐标中，无需表面变换。混合系统的静态条目仍用同一张固定星图。

| 指令草案 | 行为 |
|---|---|
| /stellar profile list | 列出有效配置 ID，标记默认和当前项 |
| /stellar profile get | 返回当前配置、来源和每个维度的 system/body；控制台也可用 |
| /stellar profile set stellar:triple | 全服切换，参数补全来自已校验的 profile 表 |
| /stellar profile reset | 清除存档覆盖，重新采用数据包默认值，保留模拟进度 |

查询开放，写入要求管理权限（建议等级 2）。选择优先级为主世界 SavedData 中的 overrideId > startup.defaultProfile > 原版。即使显式 set 的 ID 等于默认项，也记录覆盖来源。重启遇缺失覆盖时保留该 ID，告警并尝试默认项。默认项也不可用时回退原版。运行中 /reload 若无法解析当前选择，保留整份旧运行状态并列出资源、字段和错误；修复后重载。无效的非活动配置禁止补全和切换。

切换时先生成不可变绑定表并检查 02 的系统预算与存档兼容性。失败不写覆盖、不停旧实例。成功在 tick 边界一次交换，代次递增；仍被引用的系统沿用实例，失去最后一个引用的系统按最近完整快照冻结，重新激活从冻结点继续。存档按 systemId 和动力学摘要核对，改维度、贴图或自转不重置轨道和引力。相同有效绑定且定义未变时只更新覆盖来源。

同步先发 generation、profileId、dimensionId、systemId、bodyId、星体定义及时间基线，再接入该代快照。客户端只接受当前维度和当前代的数据，丢弃旧插值与目标缓存，基线未齐时临时用原版。登录、跨维度和重连都发送完整基线。传送过程中只按客户端实际世界键应用绑定。

## 0° 观测点的几何定义

本章 systems schema 2 取代 01 的全局 observer 和 dayAnchor，以及 03 的中心观测公式。旧样例保留作算法测试。迁移时把旧 observer 的天体 ID 移至 profile；固定空间坐标无法唯一推断星体，需作者指定。去掉 dayAnchor 后，日行由实际自转和公转共同决定，不保证太阳正午对齐 MC 6000 tick。仅改变天空视觉。

首版所有自转轴取星系 +Z，0° 经线在相位为零时指向 +X。spin.period 为正的恒星自转秒数，phaseDeg 为历元时本初子午线的朝向（默认 0°），缺省 spin 时不自转。经度固定为零并不意味着经线在惯性空间静止。t 使用 02 的星系展示秒，引力系统与位置插值使用同一时刻。长时间运行先取余再求角度。

    θ = radians(phaseDeg) + 2π (t mod period) / period
    Up    = (cos θ, sin θ, 0)
    East  = (−sin θ, cos θ, 0)
    North = (0, 0, 1)
    Psite = Pbody + radius × Up
    q     = (Ptarget − Pbody) − radius × Up
    MC    = (dot(q, East), dot(q, Up), −dot(q, North))

用真实半径，不乘 visualScale。隐藏宿主本身，角宽和月相从 Psite 算。直接对 q 做点积后归一化；地平线处按方片与水平面的交线裁剪，不按中心整颗剔除。相同绑定每帧只算一次基向量。示例地球相位 90°、太阳初始在 −X 侧，因地表偏移其中心略低于东方地平线。

## 验收要点

- θ=0，观测半径 R，宿主在原点：(2R,0,0) 在天顶，(R,R,0) 在正东，(R,0,R) 在正北。θ=90° 时观测点转到 (0,R,0)。
- 主世界和末地对比同一快照，分别看见月球和地球，宿主不绘制。下界维持原版。两名相距一万格的同维度玩家在相同朝向下天体位置一致。
- solar → triple → 重启 → reset，检查覆盖持久化、旧包丢弃和 solar 时钟恢复。故意拼错 moon 或将其改为 locked，重载应报出维度和字段路径，旧天空继续显示。
