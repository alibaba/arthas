# Download

## Download full package

### Download from maven central

Latest Version, Click To Download: [![](https://img.shields.io/maven-central/v/com.taobao.arthas/arthas-packaging.svg?style=flat-square "Arthas")](https://arthas.aliyun.com/download/latest_version)

### Download from Github Releases

[https://github.com/alibaba/arthas/releases](https://github.com/alibaba/arthas/releases)

### What's in the full package?

To use Arthas on a machine without Internet access, copy the full package to the machine, unzip it and run `java -jar arthas-boot.jar` from the extracted directory. The launcher looks for Arthas in its own directory first, so keep the files together.

| File                                 | Description                                                                               |
| ------------------------------------ | ----------------------------------------------------------------------------------------- |
| `arthas-boot.jar`, `as.sh`, `as.bat` | Choose one of these launchers to start Arthas with Java, a shell or a Windows batch file. |
| `install-local.sh`                   | Installs the JAR files under `~/.arthas/lib/` for the current user.                       |
| `as-service.bat`                     | Starts Arthas for a Java process running as a Windows service.                            |
| `arthas-agent.jar`                   | The Java agent that loads `arthas-core.jar` into the target JVM.                          |
| `arthas-core.jar`                    | The Arthas server and diagnostic commands.                                                |
| `arthas-spy.jar`                     | The API called by instrumented bytecode.                                                  |
| `arthas-client.jar`                  | The command-line client that connects to the Arthas server.                               |
| `arthas.properties`, `logback.xml`   | Configuration files for [Arthas](arthas-properties.md) and logging, respectively.         |
| `async-profiler/`, `lib/`            | Native libraries for [profiler](profiler.md) and [vmtool](vmtool.md), respectively.       |
| `math-game.jar`                      | The sample application used in the [Quick Start](quick-start.md).                         |

### Use as.sh

Download and unzip, find `as.sh` in the directory. Start it in bash:

```bash
./as.sh
```

Print usage:

```bash
./as.sh -h
```

### Use arthas-boot.jar

Download and unzip, find `arthas-boot.jar` in the directory. Start with `java` command:

```bash
java -jar arthas-boot.jar
```

Print usage:

```bash
java -jar arthas-boot.jar -h
```

## Download Offline Help Documentation

Latest Version Documentation, Click To Download:[![](https://img.shields.io/maven-central/v/com.taobao.arthas/arthas-packaging.svg?style=flat-square "Arthas")](https://arthas.aliyun.com/download/doc/latest_version)

---

:::warning
If you need to diagnose applications running on JDK 6/7, please click [here to download arthas 3](https://arthas.aliyun.com/3.x/en/doc/download.html).
:::
