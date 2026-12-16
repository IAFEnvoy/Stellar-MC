# 04 · 本机 Unity 程序集调查

在两款游戏各自的 Data/Managed 下用 .NET SDK 9.0.312 的 PEReader 和 MetadataReader 读取类型、方法定义和程序集引用。未运行游戏代码。下文是静态结构证据；方法存在不代表所有场景都启用该路径。

## Universe Sandbox 36.4.4

GiantArmy.Mathematics.dll 提供 Mathematics.Vector3D、DynamicCoordinateSystem、HermiteInterpolatorDouble、NumericalSolvers，以及空间分区命名空间下的 KDTree 和 SPHParticleTreeNode。NumericalSolvers 可见方法名：ConjugateGradient、NewtonRaphson。不能单凭这些类型断定引力采用树算法，或把 Hermite 插值当作时间积分。

GiantArmy.dll 的程序集引用表包含 GiantArmy.Mathematics。主库中与积分和引力有关的 DOTS 类型包括：DOTS.GravityEnabled、DOTS.GravityEffectsSystem、DOTS.GravitySystem、DOTS.IntegratorBaseSystem、DOTS.Integrators.OrientationIntegratorSystem、DOTS.Integrators.VerletIntegration、DOTS.Integrators.VerletSystem。

| 在主库读到的符号 | 对 Stellar 的启发 |
|---|---|
| DOTS.IntegratorBaseSystem.FindLowestSafeTimestep、EstimateRequiredSubsteps | 把稳定性允许的最大步长与本轮可执行的步数分开记录 |
| GravityValidation、BuildGravityJob | 在派发计算前检查输入和天体对；小规模直接在唯一工作线程内求和 |
| IntegratorSubstepSystemGroup、PreIntegratorSubstepSystemTimer、PostIntegratorSubstepSystemTimer | 单独计时每个物理子步，避免仅监控服务器 tick 而漏掉模拟持续落后 |
| NbodyWriteSystem.WriteToNBody、NbodyReadSystem.ReadFromNBody | 将可变积分状态与外部展示状态隔离 |

具体决策：在 01 的近遇检查之外，增加只读预检。令 hSafe 为所有天体对当前允许步长的最小值，模拟目标跨度 Δt 对应至少 ceil(Δt/hSafe) 个估计子步。若 h > hSafe，拒绝开始这一批并提示安全上界；若 h 合格而 ceil(Δt/h) 超出预算，按 02 降低时间倍率。预检可并入已有成对循环，不能替代漂移途中的碰撞检查。调试面板并列显示 h、hSafe、请求步数和实际完成步数，区分数值故障与机器负载。

## Spaceflight Simulator

Assembly-CSharp.dll 的 SFS.World.Orbit 同时暴露 GetPositionFromEccentricAnomaly、GetVelocityAtTrueAnomaly、GetLocation、GetEllipseArray_Optimized、FindEncounters 等方法。这说明轨道状态查询、曲线采样和相遇处理有各自的入口。Stellar 首版仅需查询当前状态；将来做望远镜轨迹预览时才按需采样曲线，缓存相对父体的顶点，避免每帧为每颗星生成整圈轨迹。

本次没有沿方法体确认积分阶数、默认算法、调度线程数或轨道求根细节。01 的 Leapfrog 和牛顿迭代是 Stellar 选型。
