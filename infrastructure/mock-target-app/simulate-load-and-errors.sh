#!/usr/bin/env bash
# simulate-load-and-errors.sh
# Generates continuous synthetic telemetry and randomly injects NullPointerException ERROR logs.

TARGET_URL="${TARGET_URL:-http://localhost:8080/api/payments}"
LOKI_URL="${LOKI_URL:-http://localhost:3100/loki/api/v1/push}"
SENTINEL_URL="${SENTINEL_URL:-http://localhost:8081/api/sentinel/logs}"
ITERATIONS="${1:-10}"
DELAY="${DELAY:-2}"

echo "Starting telemetry & random error generator against $TARGET_URL (Loki: $LOKI_URL, Sentinel: $SENTINEL_URL)..."

for i in $(seq 1 "$ITERATIONS"); do
    TIMESTAMP=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
    RAND_VAL=$((RANDOM % 10))

    if [ "$RAND_VAL" -lt 3 ]; then
        # 30% chance: Random Error
        echo "[$TIMESTAMP] Generating random failure payload (Null account)..."
        LOG_MSG="$TIMESTAMP [ERROR] NullPointerException in PaymentProcessor.java:42 account was null when computing balance"
        
        # Send to Sentinel REST endpoint
        curl -s -X POST "$SENTINEL_URL" \
            -H "Content-Type: application/json" \
            -d "{\"service\":\"mock-target-app\",\"logMessage\":\"$LOG_MSG\"}" > /dev/null 2>&1 || true
            
        echo "[$TIMESTAMP] Emitted: $LOG_MSG"
    else
        # 70% chance: Normal transaction
        echo "[$TIMESTAMP] Generating normal transaction (Amount: \$${RANDOM})..."
        LOG_MSG="$TIMESTAMP [INFO] Successfully processed payment for account acc-$i"
        
        curl -s -X POST "$SENTINEL_URL" \
            -H "Content-Type: application/json" \
            -d "{\"service\":\"mock-target-app\",\"logMessage\":\"$LOG_MSG\"}" > /dev/null 2>&1 || true
    fi

    sleep "$DELAY"
done

echo "Simulation completed."
