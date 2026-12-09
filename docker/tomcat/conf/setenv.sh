# Tomcat sources this script with /bin/sh.
LD_LIBRARY_PATH="$CATALINA_HOME/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
export LD_LIBRARY_PATH

# Decode BASE64_<variable> values without evaluating them as shell commands.
for key in $(env | sed -n 's/^\(BASE64_[a-zA-Z_][a-zA-Z0-9_]*\)=.*/\1/p'); do
    value=$(printenv "$key" | base64 -d) || exit 1
    export "${key#BASE64_}=$value"
done

# Set context.xml based on the REDIS_HOST environment variable.
if [ -n "$REDIS_HOST" ]; then
    export REDIS_PORT="${REDIS_PORT:-6379}"
    cp "$CATALINA_HOME/conf-examples/context-redis.xml" "$CATALINA_HOME/conf/context.xml"
    echo "Using context-redis.xml"
else
    cp "$CATALINA_HOME/conf-examples/context-default.xml" "$CATALINA_HOME/conf/context.xml"
    echo "Using context-default.xml"
fi
