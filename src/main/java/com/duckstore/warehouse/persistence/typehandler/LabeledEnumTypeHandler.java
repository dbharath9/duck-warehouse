package com.duckstore.warehouse.persistence.typehandler;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Labeled;
import com.duckstore.warehouse.api.Size;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Maps Java enum constants (XLARGE) to the labels stored in MySQL ENUM columns (XLarge).
 * MyBatis creates one instance per type listed in {@link MappedTypes}, passing the enum class.
 */
@MappedTypes({Color.class, Size.class})
public class LabeledEnumTypeHandler<E extends Enum<E> & Labeled> extends BaseTypeHandler<E> {

    private final Class<E> type;
    private final Map<String, E> byLabel;

    public LabeledEnumTypeHandler(Class<E> type) {
        if (type == null) {
            throw new IllegalArgumentException("Type argument cannot be null");
        }
        this.type = type;
        this.byLabel = Arrays.stream(type.getEnumConstants())
                .collect(Collectors.toUnmodifiableMap(Labeled::label, Function.identity()));
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, E parameter, JdbcType jdbcType)
            throws SQLException {
        ps.setString(i, parameter.label());
    }

    @Override
    public E getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return toEnum(rs.getString(columnName));
    }

    @Override
    public E getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return toEnum(rs.getString(columnIndex));
    }

    @Override
    public E getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return toEnum(cs.getString(columnIndex));
    }

    private E toEnum(String label) {
        if (label == null) {
            return null;
        }
        E value = byLabel.get(label);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + type.getSimpleName() + " label in DB: " + label);
        }
        return value;
    }
}
