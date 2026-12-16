# Stellar API

将 Stellar 的 JAR 放入开发项目的 `libs/`，在 Gradle 的 `dependencies` 中加入 `implementation files('libs/stellar-1.0.0.jar')`。运行时安装 Stellar。若做可选联动，把引用 Stellar 类型的代码放进单独的兼容类，仅在检测到 `stellar` 后加载。

## 温度系统示例

在服务端主线程每秒按维度查询一次，复用结果更新该维度的玩家。下面的示例让一颗正午直射的默认恒星提供约 8 度增温。系数由接入模组选择。没有接管的维度沿用原来的温度计算。

```java
import com.iafenvoy.stellar.api.StellarApi;
import net.minecraft.server.level.ServerLevel;

public final class StellarClimate {
    public static double targetCelsius(ServerLevel level, double baseCelsius, double fallbackCelsius) {
        return StellarApi.sky(level)
                .map(sky -> baseCelsius + 8.0 * sky.directHeat())
                .orElse(fallbackCelsius);
    }
}
```

`StellarApi.sky(level)` 在启动前、停止后和未绑定维度返回 `Optional.empty()`。已接管但没有恒星的维度会返回有效快照，受热量为零。快照可跨线程只读，后续更新请重新查询。切换运行配置立即更新快照，单独重载数据包沿用当前运行配置。

- `profileId()`、`dimensionId()`、`systemId()` 标识当前运行环境。`simulationSeconds()` 是模拟秒数，切换配置或调时间时可能回退。热惯性可按服务器 tick 单独积分。
- `observer()` 提供所在星体的局部 ID、半径（米）和赤道观测点的旋转相位（弧度）。全静态天空没有观测星体。
- `daylight()` 是平滑后的昼夜亮度，范围 0 到 1。`directHeat()` 是瞬时水平面相对受热量，可超过 1，无摄氏度或瓦特单位。两者均计入日食遮挡，未计入天气、地形和方块。接入方可按位置另行处理。
- `bodies()` 按从远到近列出天空快照中的星体，包含地平线下的星体，排除观测者和装饰背景。`body("sun")` 按星系内 ID 查找。`star().isPresent()` 可以识别恒星，包括衰减到零的恒星。
- `x()`、`y()`、`z()` 为 MC 世界坐标的单位方向，分别朝东、上、南。`altitudeRadians()` 为中心高度角。`angularRadiusRadians()` 包含显示缩放。`geometry()` 提供真实半径和观测点到星体中心的距离，单位均为米，锁定星体没有该数据。

## 数据包

在星体定义中设置以下字段，距离单位为米。

```json
{
  "daylight": {
    "brightness": 1.0,
    "heat": 1.5,
    "fadeStart": 160000000000,
    "maxDistance": 300000000000
  }
}
```

`daylight.brightness` 取值 0 到 1，默认为 1。它缩放昼夜光照和望远镜曝光，不改变着色器发光强度或 API 返回的距离权重。黑洞预设的 `brightness` 和 `heat` 均为 0.08。望远镜的有效亮度为 `brightness × distanceWeight × renderer.intensity × visibleLightFraction`，低于 0.1 时不会触发失明或对应进度。

单颗恒星的 `directHeat()` 等于 `heat × distanceWeight × max(0, y) × visibleLightFraction`，多颗恒星直接相加。`heat` 是非负有限数，默认 1，仅影响受热参考值。`distanceWeight()` 在衰减区内从 1 平滑降至 0。未配置距离时权重恒为 1。需要平方反比模型时，可直接用 `geometry().distanceMeters()`（先解包 Optional）和自定义光度计算。渲染光晕和望远镜倍率不参与受热计算。视觉缩放会影响遮挡面积。

## 日食

`SkySnapshot.isEclipsed()` 表示有被遮挡的恒星位于地平线上方。`SkyBody.eclipseCoverage()` 返回该恒星被遮挡的比例，`visibleLightFraction()` 返回剩余比例，范围均为 0 到 1。遮挡基于朝向和缩放后的方形本体，不含光晕和星环。多个遮挡者的投影取并集。锁定天体视为无限远，同距离的天体互不遮挡。

默认 `stellar:solar` 配置在 `/time set 13113361` 达到日全食。`/time pause` 可以固定位置，`/time resume` 恢复时间流逝。时间跳转后的天空亮度最多需 40 个服务端 tick 过渡。

## 背景处理器注册表

`stellar:background_processor` 是 NeoForge 同步注册表。扩展模组在两端使用同一 ID 注册处理器，数据包在 `stellar/systems/*.json` 的 `background.processors` 中组合图层。服务端在读配置时校验参数，向客户端同步配置和种子。只改数据包时，执行 `/reload` 后再用 `/stellar profile set <配置 ID>` 应用。新增 Java 类型需要重启游戏。网络协议版本为 17。

### 注册静态图层

每个图层独立实现 `BackgroundProcessor`。注册表保存 `MapCodec`，由 `type` 字段选择解码器。`codec()` 必须返回注册时使用的同一实例。下例用带符号的 ARGB 整数配置颜色。

```java
public record Beacon(int argb) implements BackgroundProcessor {
    public static final MapCodec<Beacon> CODEC = Codec.INT.fieldOf("argb").xmap(Beacon::new, Beacon::argb);

    @Override
    public MapCodec<Beacon> codec() { return CODEC; }

    @Override
    public Layer prepare(long seed) {
        return new Layer(1, sink -> {
            double a = new SplittableRandom(seed).nextDouble(Math.TAU);
            sink.add((float) StrictMath.cos(a), 0, (float) StrictMath.sin(a), .004f, argb, false);
        });
    }
}
```

在扩展模组的公共构造函数中注册。

```java
DeferredRegister<MapCodec<? extends BackgroundProcessor>> layers =
        DeferredRegister.create(StellarRegistries.BACKGROUND_PROCESSOR, "example");
layers.register("beacon", () -> Beacon.CODEC);
layers.register(modBus);
```

星系配置片段如下。

```json
{
  "background": {
    "seed": 10842,
    "processors": [
      { "type": "stellar:random_stars", "count": 4800 },
      { "type": "stellar:milky_way", "count": 9600, "tiltDeg": 58 },
      { "type": "example:beacon", "argb": -30652 }
    ]
  }
}
```

类型 ID 请写完整命名空间。每个类型按出现次数派生独立种子，插入其他类型不会改变原有星点。每个背景最多 8 层、合计 32000 个点。`prepare` 在两端执行，根据已解码的参数创建图层，生成器在客户端构建缓存时运行。输出数量须与声明一致。方向为单位向量，尺寸在开区间 (0, 0.5) 内，末尾布尔值为 true 时绘制弥散云。星点大小由着色器限制在 1.8 到 4.1 像素。

### 动态渲染

纯动态图层的公共处理器可返回 `BackgroundProcessor.Layer.EMPTY`。在仅客户端加载的入口中监听 `NeoForge.EVENT_BUS`，按图层类型创建渲染器。下面假设扩展模组提供了自己的 `AuroraRenderer`，实现 `com.iafenvoy.stellar.api.render.BackgroundLayerRenderer`。

```java
NeoForge.EVENT_BUS.addListener((CreateBackgroundRendererEvent event) -> {
    if (event.config() instanceof Aurora aurora) {
        event.setRenderer(new AuroraRenderer(aurora, event.seed()));
    }
});
```

事件类位于 `com.iafenvoy.stellar.event`。每个配置图层在客户端建立缓存时触发一次事件，只能绑定一个渲染器。静态图层合批绘制后，按数据包顺序调用动态层的 `draw(view, starAngle, brightness, phase)`，随后绘制前景天体。`view` 为只读相机矩阵，`starAngle` 为弧度，`brightness` 已计入昼夜和降雨，亮度为零时跳过绘制。`phase` 每 80 个游戏 tick 循环一圈。请在 `close()` 中释放自建 GPU 资源。动态层抛出运行时异常时仅停用该层，静态生成器输出错误会使整个背景批次失效。

## 天体渲染器

协议 17 要求两端同时更新。每颗天体必须提供 `renderer.type`，旧的顶层 `texture`、`glow`、`phaseLight` 不再生效。修改星系后执行 `/reload`，再执行 `/stellar profile set <配置 ID>` 应用初始条件。渲染类型与 `daylight` 分开配置，选择日冕或黑洞不会自动提供世界照明。

下面每一行都是一个独立的 `renderer` 值。

```jsonl
{"type":"stellar:planet","texture":"stellar:earth"}
{"type":"stellar:satellite","texture":"stellar:moon"}
{"type":"stellar:corona","texture":"stellar:sun","color":"#FFF3CC","intensity":1}
{"type":"stellar:moon","texture":"stellar:moon","phaseLight":"sun","color":"#ADCEFF","intensity":0.42}
{"type":"stellar:black_hole","rotationSpeed":0.5,"diskTilt":15,"lensingStrength":1,"color":"#FFCA8F","intensity":1}
```

- 通用字段 `color` 默认为 `#DDEAFF`，`intensity` 范围为 0 到 4，默认 0.8。贴图 `example:rock` 对应 `assets/example/textures/sky/rock.png`。
- 行星可选 `equator` 或 `ringOrbit`，两者互斥。普通卫星使用固定贴图。
- 月相渲染器要求天体未锁定，`phaseLight` 指向同一星系中另一颗可运动天体的 ID。服务端根据光源与观测方向计算 16 帧月相。满月使用 `rock.png`，其余为 `rock_phase_1.png` 到 `rock_phase_15.png`，新月为第 8 帧。
- 黑洞无需贴图。`rotationSpeed` 范围 0 到 10，默认 0.5 对应 160 游戏刻一周期，0 为静止。`diskTilt` 为画面内旋转角，单位为度，范围 -360 到 360，默认 15。`lensingStrength` 控制背景折射强度，范围 0 到 10，默认 1。

### 注册第三方类型

两端安装扩展，在公共入口将类型挂到模组事件总线 `modBus`。注册表键位于 `com.iafenvoy.stellar.registry.StellarResourceKeys`。`BodyRendererType` 通过 `codec()` 返回自身的 `MapCodec`。需要月相时覆盖 `phaseLight()`，返回光源 ID。

```java
public record BeaconBody(float pulse) implements BodyRendererType {
    public static final MapCodec<BeaconBody> CODEC = Codec.floatRange(0, 1).fieldOf("pulse")
            .xmap(BeaconBody::new, BeaconBody::pulse);

    @Override
    public MapCodec<BeaconBody> codec() { return CODEC; }
}
```

```java
DeferredRegister<MapCodec<? extends BodyRendererType>> types =
        DeferredRegister.create(StellarRegistries.BODY_RENDERER, "example");
types.register("beacon", () -> BeaconBody.CODEC);
types.register(modBus);
```

仅在客户端入口监听 `com.iafenvoy.stellar.event.CreateBodyRendererEvent`。下例的 `BeaconRenderer` 由扩展实现 `com.iafenvoy.stellar.api.render.BodyRenderer`。

```java
NeoForge.EVENT_BUS.addListener((CreateBodyRendererEvent event) -> {
    if (event.config() instanceof BeaconBody body) {
        event.setRenderer(new BeaconRenderer(body.pulse()));
    }
});
```

首次同步或切换配置时，服务端通过 `StreamCodec.composite` 同步背景和各天体的类型化配置。加载时检查静态配置包大小，上限 1 MiB。逐帧包只传 ID 和动态状态。客户端按维度和 epoch 匹配两个包，每个天体创建一个实例。`draw(BodyRenderContext)` 可绑定自定义管线，读取 `point()`、视图矩阵、像素尺度、透明度和游戏时间。`BodyRenderContext` 位于 `com.iafenvoy.stellar.api.render`，仅在当前绘制期间有效。日食遮挡体由天空渲染器统一绘制剪影。切换配置或绘制失败时调用 `close()`，扩展在此释放自有 GPU 资源。


## 存档与升级

新存档键为 `stellar:universe_v2`，使用结构化 NBT 保存配置选择和模拟状态。旧存档数据保留在原键下，不自动迁移。背景使用 `background.processors`，发光参数使用天体的 `daylight`，轨道角使用 `longitudeOfAscendingNode` 和 `argumentOfPeriapsis`。客户端和服务端需同时升级。
