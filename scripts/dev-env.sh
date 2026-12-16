set -a
[ -f .env ] && . ./.env
set +a
export MYSQL_URL="jdbc:mysql://localhost:3307/paypulse?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export REDIS_HOST=localhost REDIS_PORT=6380
export KAFKA_BOOTSTRAP=localhost:9094
export MONGO_URI="mongodb://${MONGO_USER}:${MONGO_PASSWORD}@localhost:27018/paypulse?authSource=admin"
echo "PayPulse dev environment loaded (MySQL :3307, Mongo :27018, Redis :6380, Kafka :9094)"
