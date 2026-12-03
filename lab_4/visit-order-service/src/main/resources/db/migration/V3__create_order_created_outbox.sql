CREATE TABLE order_created_outbox (
    order_id INTEGER PRIMARY KEY,
    visit_id INTEGER NOT NULL,
    client_id INTEGER NOT NULL
);
