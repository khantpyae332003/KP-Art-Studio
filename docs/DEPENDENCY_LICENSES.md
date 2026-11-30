# Dependency licenses

The app uses Java and Android platform APIs. Gradle 8.9 and Android Gradle Plugin 8.7.3 are build tooling. The official Gradle wrapper is Apache-2.0. Unit tests use JUnit 4.13.2 (EPL-1.0) and org.json 20240303 (JSON License). AndroidX Test Runner 1.6.2 and AndroidX JUnit 1.2.1 (Apache-2.0) live in the separate test APK. The application source remains GPL-3.0.

Alpha 03 bundles ONNX Runtime Android 1.22.0 (MIT) for optional CPU segmentation. The APK contains the runtime and the production app does not bundle the model. The model's license and provenance are tracked in the [registry](MODEL_REGISTRY.md).

The in-app About menu exposes the GPL-3.0 text, MIT text and upstream ONNX Runtime notices. The ONNX notices were recovered from the checksum-verified upstream ONNX Runtime 1.22.0 Python wheel. [Release metadata](https://pypi.org/pypi/onnxruntime/1.22.0/json)
