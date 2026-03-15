# Hospital Monitoring Agent

轻量级Java监控代理，用于收集医院内网服务器、Tomcat和MySQL的性能指标。

## 功能特性

- ✅ **系统监控**: CPU、内存、磁盘、负载等系统指标
- ✅ **Tomcat监控**: JVM内存、线程数、请求统计、会话数等
- ✅ **MySQL监控**: 连接数、查询性能、缓冲池命中率等
- ✅ **自动注册**: 启动时自动向监控服务器注册
- ✅ **持久化令牌**: 认证令牌本地存储，重启后无需重新注册
- ✅ **配置灵活**: 通过环境变量轻松配置监控目标

## 快速开始

### 1. 构建项目
```bash
mvn clean package
```

### 2. 运行代理
```bash
java -jar target/monitoring-agent-1.0.0.jar
```

### 3. Docker运行
```bash
docker build -t hospital-monitoring-agent .
docker run -d \
  --name monitoring-agent \
  -e SERVER_URL=http://your-monitoring-server:8080 \
  -e AGENT_NAME=hospital-ward-1 \
  -e TOMCAT_ENABLED=true \
  -e TOMCAT_JMX_HOST=localhost \
  -e TOMCAT_JMX_PORT=9999 \
  -e MYSQL_ENABLED=true \
  -e MYSQL_HOST=localhost \
  -e MYSQL_PORT=3306 \
  -e MYSQL_USERNAME=monitor \
  -e MYSQL_PASSWORD=your-password \
  hospital-monitoring-agent
```

## 环境变量配置

| 变量 | 默认值 | 说明 |
|------|--------|------|
| `SERVER_URL` | `http://localhost:8080` | 监控服务器地址 |
| `AGENT_NAME` | `hospital-agent-{hostname}` | 代理名称 |
| `TOMCAT_ENABLED` | `false` | 是否启用Tomcat监控 |
| `TOMCAT_JMX_HOST` | `localhost` | Tomcat JMX主机 |
| `TOMCAT_JMX_PORT` | `9999` | Tomcat JMX端口 |
| `MYSQL_ENABLED` | `false` | 是否启用MySQL监控 |
| `MYSQL_HOST` | `localhost` | MySQL主机 |
| `MYSQL_PORT` | `3306` | MySQL端口 |

## 监控指标

### 系统指标
- CPU使用率 (%)
- 内存使用率 (%)
- 磁盘使用率 (%)
- 系统负载平均值
- 网络I/O (待实现)

### Tomcat指标
- 堆内存使用 (MB)
- 非堆内存使用 (MB)
- 线程数
- 活跃会话数
- 请求总数
- 错误请求数
- 处理时间 (ms)

### MySQL指标
- 连接数
- 线程连接数
- 线程运行数
- 查询总数
- 慢查询数
- 运行时间 (秒)
- 缓冲池命中率 (%)

## 依赖要求

- **Java 17+**
- **Tomcat JMX**: 需要在Tomcat中启用JMX远程管理
- **MySQL用户**: 需要有`SHOW GLOBAL STATUS`权限

## 安全说明

- 所有通信通过HTTP/HTTPS进行
- 使用JWT令牌进行身份验证
- 敏感配置通过环境变量传递
- 代理以非root用户运行