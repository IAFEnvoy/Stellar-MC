# 01 · 数据模型与运动求解

## 配置契约

建议数据包路径 data/<namespace>/stellar/systems/<name>.json，资源包路径 assets/<namespace>/textures/sky/<name>.png。以下为三个完整的设计样例，短 ID 在文件内解析，贴图名省略 textures/sky/ 和 .png。使用 Codec 解码后做跨字段校验，错误带资源 ID、字段路径和原因。

统一采用右手系，XY 为参考平面，+Z 为北极。长度 m、质量 kg、时间 s、速度 m/s，配置角度为度，内部弧度、double。t=0 对应星系创建时刻。observer 是天体 ID（从中心观察，隐藏自身）或固定三维位置。radius 是物理半径，visualScale 默认 1，只放大绘制尺寸。epoch 时刻以外的状态不写回数据包。

### 纯静态

```json
{"schema":1,"mode":"orbit","observer":[0,0,0],"bodies":[
  {"id":"beacon","locked":true,"azDeg":0,"altDeg":30,"widthDeg":2,"texture":"stellar:red"}
]}
```

方位角从北向东为正。预计算 MC 世界单位方向 (cos alt sin az, sin alt, −cos alt cos az) 和四角；放在远背景，不随自转或观测者平移改变。禁止同时声明质量、速度、父节点或轨道，禁止充当观察者和父节点。运行中锁定时可将当前方位、仰角和角宽烘焙进新配置；删除动力学成员会改变系统，须显式重建，不能偷偷保留引力。

### 轨道：教学版日地月

```json
{"schema":1,"mode":"orbit","observer":"earth","dayAnchor":"sun","secondsPerTick":3.6,"bodies":[
  {"id":"sun","origin":true,"radius":696000000,"texture":"stellar:sun"},
  {"id":"earth","radius":6371000,"texture":"stellar:earth","orbit":{"parent":"sun","a":149600000000,"e":0.0167,"period":31557600}},
  {"id":"moon","radius":1737000,"texture":"stellar:moon","orbit":{"parent":"earth","a":384400000,"e":0.055,"period":2360592,"i":5.15,"M0":180}}
]}
```

origin 表示轨道树的零点，参与父链查询和观察变换，绝非固定天空方向。首版只接受一棵有根树。拒绝重复、环、孤儿、非有限值、a 或 period 非正、e 不在 [0,1) 内的输入。i、升交点经度 Ω、近心点幅角 ω、初始平近点角 M0 缺省为零。周期显式指定以支持虚构世界。

1. 加载时拓扑排序并缓存 Q = Rz(Ω) Rx(i) Rz(ω)，右侧矩阵先作用于列向量。
2. M = wrapToPi(M0 + 2π (t mod period)/period)。解 E − e sin E = M。以 M 起步，牛顿更新 E -= (E − e sin E − M)/(1 − e cos E)。残差 < 1e−12 即停；越出 [−π,π]、导数过小或 10 次未收敛，回到原区间二分至多 48 次。椭圆情况下函数单调。
3. r = (a(cos E − e), a√(1−e²) sin E, 0)，p = pParent + Qr。每帧同一时间只求每节点一次，复杂度 O(N)。可直接查询未来或过去。月球相对地球优先直接取 Qr，减少大数相减。

回归：e=0 时 0、T/4、T/2 分别落在 +X、+Y、−X；椭圆近远点距离 a(1∓e)。让 e=0.999、M 接近零，验证二分回退。样例初始月球位于地球向日侧，可用于遮挡测试。

### 引力：非对称三体初态

```json
{"schema":1,"mode":"gravity","observer":[0,-80000000,20000000],"secondsPerTick":10,"step":1,"epsilon":1000,"bodies":[
  {"id":"a","mass":1e24,"radius":200000,"p":[-10000000,0,0],"v":[0,-1800,0],"texture":"stellar:red"},
  {"id":"b","mass":1e24,"radius":200000,"p":[10000000,0,0],"v":[0,1400,0],"texture":"stellar:blue"},
  {"id":"c","mass":5e23,"radius":150000,"p":[0,15000000,0],"v":[0,800,0],"texture":"stellar:gold"}
]}
```

初始总动量为零。该例用于观察近遇，不承诺长期稳定。质量、半径、步长和软化长度均须为有限正数。拒绝初始重叠。无需预定义轨道；把位置和速度合成一阶常微分方程组（ODE），每个天体六个未知量：

```text
dp_i/dt = v_i
dv_i/dt = Σ(j≠i) G m_j (p_j−p_i) / (|p_j−p_i|²+ε²)^(3/2)
G = 6.67430e−11 m³/(kg·s²)
```

采用固定步长二阶 Leapfrog（Kick–Drift–Kick）。初次算 a(p)，以后复用上一步末加速度。每对只算一次：d=pj−pi，s=G/(dot(d,d)+ε²)^(3/2)，ai += mj s d，aj -= mi s d。每步清空新加速度缓冲，按稳定 ID 顺序遍历 i<j。

```text
vHalf = v + h*a/2
pNext = p + h*vHalf
checkEncounter(p, pNext, vHalf)
aNext = acceleration(pNext)
vNext = vHalf + h*aNext/2
validateFiniteThenCommit(pNext, vNext, aNext, stepIndex+1)
```

软化会改变短程力，不能用来代替误差控制。对每对在漂移线段上求最近距离：u=clamp(−dot(d,Δd)/|Δd|²,0,1)，无相对位移时取 0，r=|d+uΔd|。若 r≤Ri+Rj，或 h>0.02 min(√(r³/G(mi+mj)), r/|ΔvHalf|)，拒绝整步并暂停该系统；零速度对应无穷穿越时间。面板报告天体对和建议减小 h。首版不处理合并、碎裂和相对论。降低播放速度只能减负，不能修复步长误差。

验证：两等质量 m、间距 d 的圆轨道，分别以相反切向速度 √(G m d²/[2(d²+ε²)^(3/2)]) 绕质心转。取 h=T/1000，跑 100 周期，记录最大相对能量误差（目标 <1e−4）、质心漂移和角动量。势能用 −G mi mj/√(r²+ε²)。短时比较 h、h/2、h/4 在同一终点的位置差，比值应接近 4。混沌三体长期以守恒量和近遇诊断验收，不要求两条不同步长轨迹永远重合。
