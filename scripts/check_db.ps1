$env:PGPASSWORD = "baove_dev"

Write-Host "Soldiers:"
psql -U baove -h localhost -d baove -c "SELECT id, service_number, full_name, unit_id FROM soldiers ORDER BY id LIMIT 5;"

Write-Host "Officers:"
psql -U baove -h localhost -d baove -c "SELECT id, username, role, unit_id FROM officers ORDER BY id;"

Write-Host "Devices:"
psql -U baove -h localhost -d baove -c "SELECT COUNT(*) AS total FROM devices;"