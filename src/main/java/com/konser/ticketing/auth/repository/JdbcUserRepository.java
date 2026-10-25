package com.konser.ticketing.auth.repository;

import com.konser.ticketing.auth.model.Role;
import com.konser.ticketing.auth.model.User;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JdbcUserRepository implements UserRepository {

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> new User(
            rs.getInt("id_user"),
            rs.getString("nama"),
            rs.getString("email"),
            rs.getString("password"),
            Role.fromDb(rs.getString("role")),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcUserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<User> findByEmail(String email) {
        String sql = "SELECT id_user, nama, email, password, role, created_at FROM `user` WHERE email = :email";
        return jdbc.query(sql, new MapSqlParameterSource("email", email), MAPPER).stream().findFirst();
    }

    @Override
    public boolean existsByEmail(String email) {
        String sql = "SELECT COUNT(*) FROM `user` WHERE email = :email";
        Integer count = jdbc.queryForObject(sql, new MapSqlParameterSource("email", email), Integer.class);
        return count != null && count > 0;
    }

    @Override
    public int insert(User user) {
        String sql = "INSERT INTO `user` (nama, email, password, role) VALUES (:nama, :email, :password, :role)";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("nama", user.nama())
                .addValue("email", user.email())
                .addValue("password", user.password())
                .addValue("role", user.role().dbValue());
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, params, keys, new String[]{"id_user"});
        return keys.getKey().intValue();
    }
}
