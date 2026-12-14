# ---- tahap 1: build ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
# mvnw dari Windows bisa berakhiran CRLF; ubah ke LF agar bisa jalan di Linux
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN ./mvnw -B -q dependency:go-offline
COPY src src
# tes dilewati: tes integrasi butuh database tes yang tidak ada saat build
RUN ./mvnw -B -q -DskipTests package

# ---- tahap 2: jalan ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Batas memori untuk paket gratis (0,5 GB RAM)
ENV JAVA_OPTS="-Xmx300m -Xss512k -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC"
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar app.jar"]
