#!/bin/bash
# Local development: backend on :8080, frontend on :5173 (with hot reload).
#
#   ./start.sh          use MySQL settings from .env
#   ./start.sh demo     no database needed: in-memory H2 + demo accounts
set -e

if [ -f .env ]; then
  set -a; source .env; set +a
  echo "Loaded settings from .env"
fi

PROFILE_ARG=""
if [ "$1" == "demo" ]; then
  PROFILE_ARG="-Dspring-boot.run.profiles=demo"
  echo "Demo mode: in-memory database with demo accounts"
fi

stop() { kill $BACKEND_PID $FRONTEND_PID 2>/dev/null; exit; }
trap stop INT TERM

echo "Starting backend on http://localhost:8080 (logs: backend.log)"
(cd insurance-management-system && ./mvnw -q spring-boot:run $PROFILE_ARG > ../backend.log 2>&1) &
BACKEND_PID=$!

echo "Starting frontend on http://localhost:5173"
(cd insurance-frontend && npm install --silent && npm run dev) &
FRONTEND_PID=$!

echo ""
echo "  App:      http://localhost:5173"
echo "  API docs: http://localhost:8080/swagger-ui.html"
echo "  Press Ctrl+C to stop."
wait
