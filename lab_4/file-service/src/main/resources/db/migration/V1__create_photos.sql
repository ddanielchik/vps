CREATE TABLE photos (
    id UUID PRIMARY KEY,
    owner_id INTEGER NOT NULL,
    file_name VARCHAR(120) NOT NULL,
    object_key TEXT NOT NULL UNIQUE,
    media_type TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE
);
