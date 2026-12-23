package com.ordering.util;

import java.sql.SQLException;
import org.postgresql.util.PGobject;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * 負責 Java 物件與 PostgreSQL JSONB 欄位（透過 PGobject）之間的雙向序列化與反序列化。
 */
@Component
public class JsonbMapper {

    private final ObjectMapper objectMapper;

    public JsonbMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 將 Java 物件序列化為 PostgreSQL JSONB 型別的 PGobject。
     */
    public PGobject toPgJsonb(Object value) {
        try {
            PGobject pgObject = new PGobject();
            pgObject.setType("jsonb");
            pgObject.setValue(value == null ? "[]" : objectMapper.writeValueAsString(value));
            return pgObject;
        } catch (SQLException | JacksonException ex) {
            throw new IllegalStateException("無法將物件轉換為 PostgreSQL JSONB PGobject", ex);
        }
    }

    /**
     * 將從 ResultSet 讀取的 JSONB 欄位（PGobject 或 String）反序列化為指定泛型物件。
     */
    public <T> T fromPgJsonb(Object rawValue, TypeReference<T> typeReference, T defaultValue) {
        if (rawValue == null) {
            return defaultValue;
        }
        String json;
        if (rawValue instanceof PGobject pgObject) {
            json = pgObject.getValue();
        } else {
            json = rawValue.toString();
        }
        if (json == null || json.isBlank()) {
            return defaultValue;
        }
        try {
            return objectMapper.readValue(json, typeReference);
        } catch (JacksonException ex) {
            throw new IllegalStateException("無法反序列化 PostgreSQL JSONB 欄位內容", ex);
        }
    }
}
