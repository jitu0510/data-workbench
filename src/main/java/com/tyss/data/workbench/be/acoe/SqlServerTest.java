//package com.tyss.data.workbench.be.acoe;
//
//import java.sql.Connection;
//import java.sql.DriverManager;
//import java.sql.ResultSet;
//import java.sql.Statement;
//
//public class SqlServerTest {
//
//    public static void main(String[] args) {
//
//        String url = "jdbc:sqlserver://49.249.28.218:8110;"
//                + "databaseName=master;"
//                + "encrypt=true;"
//                + "trustServerCertificate=true";
//
//        String username = "sa";
//        String password = "root";
//
//        try {
//            Connection conn = DriverManager.getConnection(url, username, password);
//
//            System.out.println("Connected to SQL Server!");
//
//            Statement stmt = conn.createStatement();
//
//            ResultSet rs = stmt.executeQuery(
//                    "SELECT TABLE_SCHEMA, TABLE_NAME " +
//                            "FROM INFORMATION_SCHEMA.TABLES " +
//                            "WHERE TABLE_TYPE = 'BASE TABLE'"
//            );
//
//            while (rs.next()) {
//                String schema = rs.getString("TABLE_SCHEMA");
//                String table = rs.getString("TABLE_NAME");
//
//                System.out.println(schema + "." + table);
//            }
//
//            rs.close();
//            stmt.close();
//            conn.close();
//
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//    }
//}
