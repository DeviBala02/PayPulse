set -euo pipefail
[ -f .env ] && . ./.env
BASE=${BASE:-http://localhost:3000}
PW=${SEED_PASSWORD:-ChangeMe123}
SLA=${SLA_SECONDS:-30}

login() { curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$1\",\"password\":\"$PW\"}" | sed -E 's/.*"token":"([^"]+)".*/\1/'; }
field() { sed -E "s/.*\"$1\":\"?([^\",}]+)\"?.*/\1/"; }

M=$(login merchant1); OPS=$(login ops)
echo "1) merchant1 sends a normal payment"
OK=$(curl -s -X POST "$BASE/api/payments" -H "Authorization: Bearer $M" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: demo-ok-$(date +%s)" -d '{"fromAccount":"ACC-1001","toAccount":"ACC-1002","amount":100.00}')
echo "   $OK"

echo "2) merchant1 sends a payment where the bank never answers"
KEY="demo-fail-$(date +%s)"
BAD=$(curl -s -X POST "$BASE/api/payments" -H "Authorization: Bearer $M" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" -d '{"fromAccount":"ACC-1001","toAccount":"ACC-1002","amount":500.00,"failureMode":"BANK_TIMEOUT"}')
echo "   $BAD"
TXN=$(echo "$BAD" | field txnId)

echo "3) same Idempotency-Key again: no second charge, same transaction comes back"
curl -s -X POST "$BASE/api/payments" -H "Authorization: Bearer $M" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" -d '{"fromAccount":"ACC-1001","toAccount":"ACC-1002","amount":500.00,"failureMode":"BANK_TIMEOUT"}' | field txnId

echo "4) waiting $((SLA + 15))s for PayPulse to detect the stuck payment and reverse it..."
sleep $((SLA + 15))

echo "5) ops views the timeline of $TXN"
curl -s "$BASE/processor/api/timeline/$TXN" -H "Authorization: Bearer $OPS"; echo
echo "6) reconciliation report"
curl -s "$BASE/api/reconciliation" -H "Authorization: Bearer $OPS"; echo
