# 后端镜像：只做"运行"，不做"编译"
#
# 为什么不在镜像里跑 mvn package：
#   1. 编译阶段要下载几百 MB 依赖，镜像体积会涨到 1GB 以上，每次改动都重下；
#   2. 企业里编译通常在 CI（流水线）完成，镜像只负责把产物跑起来，产物与镜像版本一一对应，可追溯；
#   3. 本机编译 zh 字符集、时区、JDK 小版本与 CI 保持一致，避免"本地能跑、镜像不行"。
# 所以这里先由 Maven 打好 jar，再由镜像 COPY 进来。
FROM eclipse-temurin:21-jre-jammy

LABEL maintainer="finance-project" \
      description="家庭财务系统后端服务"

# 中文环境：容器默认 POSIX locale，中文日志/Excel 导出会乱码
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=200"

WORKDIR /app

# 只 COPY 产物，不带源码与 target 其余内容
COPY finance-server-1.0.0.jar app.jar

# 容器内以非 root 运行（最小权限原则）
RUN groupadd -r appuser && useradd -r -g appuser appuser \
    && mkdir -p /app/logs /app/uploads \
    && chown -R appuser:appuser /app
USER appuser

EXPOSE 8080

# 健康检查：走 Actuator，编排系统据此判断容器是否真的可用
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar --spring.profiles.active=docker"]
