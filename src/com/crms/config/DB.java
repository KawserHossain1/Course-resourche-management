package com.crms.config;

import com.crms.config.DB;
import java.sql.Connection;
import java.sql.DriverManager;

public class DB {

    private static final String URL =
            "jdbc:mysql://localhost:3306/crms_db?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PASS = "185310";

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL, USER, PASS);
        } catch (Exception e) {
            throw new RuntimeException("DB Connection Failed");
        }
    }
}