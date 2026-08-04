package com.crms.dao;

import com.crms.config.DB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UserDAO {

    public static ResultSet login(String email, String passwordHash) throws Exception {

        String sql = """
            SELECT * FROM users
            WHERE email=? AND password_hash=? AND status='ACTIVE'
        """;

        Connection con = DB.getConnection();
        PreparedStatement ps = con.prepareStatement(sql);

        ps.setString(1, email);
        ps.setString(2, passwordHash);

        return ps.executeQuery();
    }
}