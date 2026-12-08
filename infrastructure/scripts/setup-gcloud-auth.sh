#!/usr/bin/env bash
set -euo pipefail

# setup-gcloud-auth.sh
# Verifies or triggers Google Cloud Application Default Credentials (ADC)
# authentication required prior to starting agent-diagnostic and agent-remediation.

echo "=========================================================="
echo " Google Cloud ADC Authentication Setup (Gemini Vertex AI) "
echo "=========================================================="

ADC_FILE="${HOME}/.config/gcloud/application_default_credentials.json"

if [ -f "$ADC_FILE" ]; then
    echo "✓ Application Default Credentials found at: $ADC_FILE"
    if gcloud auth application-default print-access-token >/dev/null 2>&1; then
        echo "✓ Existing ADC access token is valid and active."
    else
        echo "⚠ Existing ADC token is expired or requires reauthentication."
        echo "Running 'gcloud auth application-default login'..."
        gcloud auth application-default login
    fi
else
    echo "No ADC credentials found. Launching Google Cloud authentication..."
    gcloud auth application-default login
fi

# Check or set GCP Project ID
if [ -z "${GCP_PROJECT_ID:-}" ]; then
    CURRENT_PROJECT=$(gcloud config get-value project 2>/dev/null || true)
    if [ -n "$CURRENT_PROJECT" ] && [ "$CURRENT_PROJECT" != "(unset)" ]; then
        export GCP_PROJECT_ID="$CURRENT_PROJECT"
        echo "✓ Using GCP Project ID from gcloud config: $GCP_PROJECT_ID"
    else
        export GCP_PROJECT_ID="gbr-mts-wgh-hkt-dev"
        echo "ℹ GCP_PROJECT_ID defaulted to 'gbr-mts-wgh-hkt-dev'."
    fi
else
    echo "✓ Using GCP_PROJECT_ID: $GCP_PROJECT_ID"
fi

export GCP_LOCATION="${GCP_LOCATION:-europe-west1}"
echo "✓ Using GCP_LOCATION: $GCP_LOCATION"

echo "=========================================================="
echo " Google Cloud ADC setup complete! Agents are ready to run."
echo "=========================================================="
