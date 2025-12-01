# Etapa de construcción (usa Maven y Java 17)
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /app
COPY . .
# Da permisos de ejecución al wrapper de Maven
RUN chmod +x mvnw
# Compila el proyecto saltando los tests
RUN ./mvnw clean package -DskipTests

# Etapa de ejecución (imagen ligera de Java 17)
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
# Copia el JAR generado en la etapa anterior
COPY --from=build /app/target/*.jar app.jar
# Expone el puerto 8080 (o el que asigne Render)
EXPOSE 8080
# Comando para iniciar la app
ENTRYPOINT ["java", "-jar", "app.jar"]
