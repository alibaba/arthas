# 下载

## 下载全量包

### 从 Maven 仓库下载

最新版本，点击下载：[![](https://img.shields.io/maven-central/v/com.taobao.arthas/arthas-packaging.svg?style=flat-square "Arthas")](https://arthas.aliyun.com/download/latest_version?mirror=aliyun)

### 从 Github Releases 页下载

[https://github.com/alibaba/arthas/releases](https://github.com/alibaba/arthas/releases)

### 全量包里有哪些文件？

在不能访问外网的机器上使用 Arthas，可以把全量包复制到机器上，解压后在解压目录下执行 `java -jar arthas-boot.jar`。启动时会优先使用同目录下的 Arthas，请保留解压后的目录结构。

| 文件                                 | 说明                                                                       |
| ------------------------------------ | -------------------------------------------------------------------------- |
| `arthas-boot.jar`、`as.sh`、`as.bat` | 分别用 Java、Shell 或 Windows 批处理启动 Arthas，任选一种即可。            |
| `install-local.sh`                   | 将 jar 包安装到当前用户的 `~/.arthas/lib/` 目录下。                        |
| `as-service.bat`                     | 用于诊断以 Windows 服务方式运行的 Java 进程。                              |
| `arthas-agent.jar`                   | Java Agent，负责在目标 JVM 中加载 `arthas-core.jar`。                      |
| `arthas-core.jar`                    | Arthas 的核心，包括诊断命令和服务端。                                      |
| `arthas-spy.jar`                     | 提供增强后的字节码调用的接口。                                             |
| `arthas-client.jar`                  | 连接到 Arthas 服务端的命令行客户端。                                       |
| `arthas.properties`、`logback.xml`   | 分别用于配置 [Arthas](arthas-properties.md) 和日志。                       |
| `async-profiler/`、`lib/`            | 分别存放 [profiler](profiler.md) 和 [vmtool](vmtool.md) 命令使用的本地库。 |
| `math-game.jar`                      | [快速入门](quick-start.md)里的示例程序。                                   |

### 用 as.sh 启动

解压后，在文件夹里有`as.sh`，直接用`./as.sh`的方式启动：

```bash
./as.sh
```

打印帮助信息：

```bash
./as.sh -h
```

### 用 arthas-boot 启动

或者在解压后，在文件夹里有`arthas-boot.jar`，直接用`java -jar`的方式启动：

```bash
java -jar arthas-boot.jar
```

打印帮助信息：

```bash
java -jar arthas-boot.jar -h
```

## 下载离线文档

下载文档：[![](https://img.shields.io/maven-central/v/com.taobao.arthas/arthas-packaging.svg?style=flat-square "Arthas")](https://arthas.aliyun.com/download/doc/latest_version?mirror=aliyun)

---

::: warning
如需诊断 jdk 6/7 应用，请点击[此处下载 arthas 3](https://arthas.aliyun.com/3.x/doc/download.html)。
:::
