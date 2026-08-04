package com.crms.session;

public class Session {
    public static int userId;
    public static String userName;
    public static String userRole;
    public static Integer assignedSemesterId;


    public static void create(int id, String name, String role, Integer semesterId) {
        userId = id;
        userName = name;
        userRole = role;
        assignedSemesterId = semesterId;
    }


    public static void destroy() {
        userId = 0;
        userName = null;
        userRole = null;
        assignedSemesterId = null;
    }
}