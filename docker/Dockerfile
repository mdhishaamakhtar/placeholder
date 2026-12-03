FROM eclipse-temurin:25-jdk AS build

WORKDIR /src
COPY . .
RUN ./gradlew --no-daemon :server:installDist :web:assembleSite

FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=build /src/server/build/install/server /app
COPY --from=build /src/web/build/site /app/web

# JAVA_OPTS is the memory policy, and only that: by default the heap may grow to three quarters of whatever the
# container is given, which suits a server that should use the machine it's on. A deployment that pays for memory
# by the megabyte sets JAVA_OPTS itself (the README has the values the live site runs with).
ENV WEB_ROOT=/app/web \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
USER app
EXPOSE 8080
# bash, not sh: /dev/tcp is a bash feature, and the JRE image ships no curl.
HEALTHCHECK --interval=5s --timeout=2s --start-period=20s --retries=3 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/${PORT:-8080} && printf 'GET /health HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q ok <&3"]
ENTRYPOINT ["/app/bin/server"]
