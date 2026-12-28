FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
# Java recortado: el completo pesa más del doble. jdk.localedata trae los meses en español
RUN jlink --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.charsets,jdk.zipfs,jdk.management,jdk.localedata \
    --include-locales=en,es --strip-java-debug-attributes --no-man-pages --no-header-files --compress=zip-6 --output /jre
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests

FROM alpine:3.24
# Los PDF y Excel usan las letras del sistema
RUN apk add --no-cache fontconfig font-dejavu && adduser -S app
WORKDIR /app
USER app
# Sin la zona de Lima, las ventas y la caja se guardarían en UTC
ENV TZ=America/Lima PATH=/jre/bin:$PATH
COPY --from=build /jre /jre
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]
