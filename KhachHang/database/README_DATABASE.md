# HOMEMATE DATABASE

## 1. Database Information

- DBMS: PostgreSQL 18
- Database: nen_tang_dich_vu_tien_ich
- Schema: cong_viec
- Tables: 28
- Main service categories: 11
- Services: 78

## 2. Database Files

- schema.sql: Current database structure.
- seed_dev.sql: Development seed data.
- migrations/: Versioned database updates.

## 3. Important Views

### v_danh_muc_chinh

Returns active main categories and
the number of active services.

Used by the Android customer homepage.

### v_dich_vu_co_the_dat

Returns active services belonging to
active categories.

Used for browsing and searching services.

## 4. Business Rules

- Customers browse service categories.
- Customers select a specific service.
- Customers provide an address and description.
- A new order starts in CHO_NHAN status.
- Customers cannot choose a specific worker.
- Eligible workers may accept available orders.
- Only one worker can accept an order successfully.

## 5. Spring Boot Rules

- Reuse the existing schema cong_viec.
- Do not recreate tables.
- Do not rename existing columns.
- Do not execute destructive SQL automatically.
- Use environment variables for credentials.
- Android must communicate through REST API.
