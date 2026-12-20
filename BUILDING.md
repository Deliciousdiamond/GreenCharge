# 构建绿充

绿充不依赖 Gradle、Kotlin、AndroidX 或第三方库。它使用纯 Java 与 Android 框架 API，通过 Android SDK 命令行工具直接生成签名 APK。

## 需要什么

| 工具 | 用途 |
|---|---|
| JDK 8+（构建时使用 JDK 17） | `javac`、`keytool` |
| Android SDK Build-Tools 34.0.0 | `aapt`、`d8`、`zipalign`、`apksigner`、`core-lambda-stubs.jar` |
| Android Platform 29 的 `android.jar` | 编译与目标 API 29 |
| `zip`、`bash` | 打包与构建脚本 |

仓库不包含 SDK、签名密钥、密码或构建产物。`build/`、`keystore/`、`.env`、`*.jks` 都已被 Git 忽略，请保持。

## 1. 准备签名密钥

只需一次。**不要把密钥或密码提交到 Git。**

```bash
cd greencharge
cp .env.example .env
# 编辑 .env，把 KEYSTORE_PASS 改成自己的强密码
./scripts/generate-keystore.sh
```

脚本会生成 `keystore/release.jks`（PKCS12，别名 `release`）。也可以使用自己的密钥：

```bash
export KEYSTORE="/path/to/your.jks"
export KEY_ALIAS="your-alias"
export KEYSTORE_PASS="..."
```

密钥决定以后能否覆盖升级同一个应用，请妥善保管本地副本。

## 2. 构建

```bash
export ANDROID_JAR="$HOME/Android/Sdk/platforms/android-29/android.jar"
export PATH="$HOME/Android/Sdk/build-tools/34.0.0:$PATH"
export LAMBDA_STUBS="$HOME/Android/Sdk/build-tools/34.0.0/core-lambda-stubs.jar"
./build.sh
```

`build.sh` 会自动加载项目根目录的 `.env`（如果有）。产物默认是：

```text
build/GreenCharge-1.3.0.apk
```

想同时复制到其他位置：

```bash
COPY_TO="$HOME/GreenCharge-1.3.0.apk" ./build.sh
```

环境变量：

| 变量 | 必填 | 说明 |
|---|---|---|
| `KEYSTORE_PASS` | 是 | 密钥库密码；通常放在 `.env` |
| `KEYSTORE` | 否 | 默认 `keystore/release.jks` |
| `KEY_ALIAS` | 否 | 默认 `release` |
| `KEY_PASS` | 否 | 默认与 `KEYSTORE_PASS` 相同 |
| `ANDROID_JAR` | 建议显式设置 | Android Platform 29 的 `android.jar` |
| `LAMBDA_STUBS` | 建议显式设置 | dump 同级目录的 `core-lambda-stubs.jar`；脚本会先尝试从 PATH 中的 `d8` 自动定位 |
| `OUT` | 否 | 默认 `build/GreenCharge-1.3.0.apk` |
| `COPY_TO` | 否 | 构建成功后的复制目标 |

## 3. 安装

将 APK 复制到手机存储（例如 `Download/DSH-Go/`），用文件管理器点开安装。或者：

```bash
adb install -r build/GreenCharge-1.3.0.apk
```

## 在本机（Android 手机上的 Ubuntu proot）上重建

本项目的首个版本就是在这台手机上构建的。手机的 CPU 是 ARM，而 SDK 的 `aapt`/`zipalign` 是 x86_64 二进制，所以本机使用了 QEMU 用户态包装脚本：

```bash
export PATH="/root/workspace/bin:/root/workspace/sdk/android-14:$PATH"
export ANDROID_JAR="/root/workspace/sdk/android-10/android.jar"
export LAMBDA_STUBS="/root/workspace/sdk/android-14/core-lambda-stubs.jar"
cd /root/workspace/greencharge
./build.sh
```

`/root/workspace/bin/aapt` 和 `zipalign` 会把 x86_64 工具交给 `qemu-x86_64-static`；`d8` 和 `apksigner` 是 Android SDK 自带的 bash 脚本，由 JDK 执行。换一台电脑时，使用普通的 Build-Tools 目录即可，不需要这些包装脚本。

## 常见报错

### `Multiple substitutions specified in non-positional format`

`aapt` 会把包含多个 `%` 的字符串当成格式字符串。非格式化文案（如「20%–80%」）需要加 `formatted="false"`，格式化文案使用位置参数（如 `%1$d%%`）。

### `Fatal Error: Unable to find method metafactory`

编译时使用的 `android.jar` 不包含编译器生成 lambda 所需的 `LambdaMetafactory`。把 `core-lambda-stubs.jar` 加入 `-classpath`；本仓库的 `build.sh` 已经这样处理（通过 `LAMBDA_STUBS`）。

### `Unrecognized option: --Xmx1G`

SDK 的 `d8` 脚本要求写成 `-JXmx1G`，而不是 `-J-Xmx1G`。

### `aapt: command not found`

把 Build-Tools 目录加入 `PATH`。本机还需要 `/root/workspace/bin` 里的 QEMU 包装脚本。

### 安装时提示签名不一致

用同一把密钥构建升级包；更换密钥后，旧版本必须卸载。发布用密钥不要提交到仓库。
