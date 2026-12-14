# eis-engine

EIS/OIS implementation for `micam-lisa`: hardware EIS key negotiation,
vendor-capability probing support, and a gyroscope-based software
stabilisation fallback. Standalone Android library (`org.micam.lisa.eis:eis`)
with JVM unit tests.

## Why this module exists

Reverse engineering of the community MiCam A17 port (`re-camera-app`) shows
stock stabilisation has three layers:

1. Public `CONTROL_VIDEO_STABILIZATION_MODE` (portable).
2. Vendor caps `com.xiaomi.capabilities.videoStabilization.*` gating EIS per
   resolution/fps (read-only negotiation; re-probed per stream here).
3. CamX-private `SESSION_OPERATION_MODE_VIDEO_SUPEREIS(_PRO)` /
   `VIDEO_BEAUTY_WITH_PREVIEW_EIS` (SuperEIS) — **not selectable by
   third-party AOSP apps**.

This module implements (1) properly, mirrors (2) by re-negotiating per
stream config, and replaces (3) with an honest software fallback instead of
pretending SuperEIS exists publicly.

## API

- `EisNegotiator.decide(...)` — pure logic: advertised modes → `Decision`
  (`HARDWARE_ON` / `HARDWARE_PREVIEW` / `SOFTWARE_FALLBACK` / `UNAVAILABLE`).
- `SoftwareEisController` — gyro fusion via `AxisSmoother`/`EisMath`,
  emits compensated pitch/yaw/roll samples and writes an auditable CSV log.
- `EisMath` / `AxisSmoother` — pure-math core (no Android types).

OIS is negotiated through the same probe: `lisa`'s main module has no OIS
actuator in the community inventory, so OIS reports unavailable unless the
HAL advertises `LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION` — never faked.

## Build & test

```bash
./gradlew :eis:testDebugUnitTest :eis:assembleRelease
```

Consumed by [`camera-ui`](https://github.com/micam-lisa/camera-ui) via Gradle
composite build. See [`docs`](https://github.com/micam-lisa/docs) for the
dependency map.

## License

Apache-2.0.
