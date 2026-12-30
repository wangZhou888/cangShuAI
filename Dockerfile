# ---------- 构建阶段 ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build

# 先复制各模块 pom，利用 Docker 层缓存预热依赖
COPY pom.xml ./
COPY cangshu-common/pom.xml cangshu-common/
COPY cangshu-system/pom.xml cangshu-system/
COPY cangshu-framework/pom.xml cangshu-framework/
COPY cangshu-quartz/pom.xml cangshu-quartz/
COPY cangshu-generator/pom.xml cangshu-generator/
COPY cangshu-admin/pom.xml cangshu-admin/
RUN mvn -B -DskipTests dependency:go-offline || true

# 复制源码并打包
COPY cangshu-common cangshu-common
COPY cangshu-system cangshu-system
COPY cangshu-framework cangshu-framework
COPY cangshu-quartz cangshu-quartz
COPY cangshu-generator cangshu-generator
COPY cangshu-admin cangshu-admin
RUN mvn -B -DskipTests package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:25-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms512m -Xmx1024m"
COPY --from=build /build/cangshu-admin/target/cangshu-admin-1.0.0.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]