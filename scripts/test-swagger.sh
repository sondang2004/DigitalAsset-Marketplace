#!/bin/bash

echo "=== Testing Swagger UI Integration ==="
echo

BASE_URL="http://localhost:8082/auth"
GATEWAY_URL="http://localhost:8080/auth"

echo "1. Testing Swagger UI endpoints..."
echo

echo "Swagger UI (Direct):"
curl -s -o /dev/null -w "%{http_code}" "$BASE_URL/swagger-ui.html"
echo " - HTTP Status"
echo

echo "Swagger UI (Gateway):"
curl -s -o /dev/null -w "%{http_code}" "$GATEWAY_URL/swagger-ui.html"
echo " - HTTP Status"
echo

echo "2. Testing OpenAPI JSON..."
echo

echo "OpenAPI JSON (Direct):"
curl -s "$BASE_URL/v3/api-docs" | jq -r '.info.title, .info.version'
echo

echo "OpenAPI JSON (Gateway):"
curl -s "$GATEWAY_URL/v3/api-docs" | jq -r '.info.title, .info.version'
echo

echo "3. Testing API endpoints through Swagger..."
echo

echo "Health endpoint:"
curl -s "$BASE_URL/api/users/health" | jq -r '.status, .service'
echo

echo "4. Checking available endpoints..."
echo

echo "Endpoints from OpenAPI:"
curl -s "$BASE_URL/v3/api-docs" | jq '.paths | keys[]' | head -10
echo

echo "5. Testing Swagger UI redirect..."
echo

echo "Root redirect to Swagger:"
curl -s -I "$BASE_URL/" | grep -i "location"
echo

echo "✅ Swagger UI integration test completed!"