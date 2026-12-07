-- IC "Consignee (Manufacturer of Finished Product)" = po_header.vendor_details (name~address).
-- Set Rahee Infratech PO (po_header.id = 1155) to Unit-I, Howrah address.

-- 1. Check current value
SELECT id, po_no, vendor_details FROM po_header WHERE id = 1155;

-- 2. Update
UPDATE po_header
SET vendor_details = 'RAHEE INFRATECH LTD, Unit-I~107, Lakhinarayan Talla Road, Shalimar, Howrah-711103, West Bengal, India'
WHERE id = 1155;

-- 3. Verify
SELECT id, po_no, vendor_details FROM po_header WHERE id = 1155;
