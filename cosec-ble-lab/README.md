# COSEC BLE Lab

A standalone Android BLE discovery and diagnostics app.

## Current scope
- Discover nearby BLE advertisements.
- Display advertised device name, signal strength (RSSI), and public service UUIDs.
- No GATT connection, credential extraction, packet replay, or door-unlock command is implemented.

## Build
GitHub Actions builds the debug APK using the workflow at `.github/workflows/cosec-ble-lab.yml`.
