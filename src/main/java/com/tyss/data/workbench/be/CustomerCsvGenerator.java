package com.tyss.data.workbench.be;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Random;

public class CustomerCsvGenerator {

    private static final int RECORD_COUNT = 2000000;

    private static final String[] FIRST_NAMES = {
            "Amit", "Ravi", "Suresh", "Rahul", "Kiran",
            "Neha", "Pooja", "Anita", "Sneha", "Priya"
    };

    private static final String[] LAST_NAMES = {
            "Sharma", "Verma", "Patel", "Reddy", "Gupta",
            "Iyer", "Mehta", "Singh", "Nair", "Das"
    };

    private static final String[] CITIES = {
            "Bangalore", "Mumbai", "Delhi",
            "Chennai", "Hyderabad", "Pune", "Kolkata"
    };

    private static final String[] GENDERS = { "M", "F", "O" };

    public static void main(String[] args) throws IOException {

        String fileName = "customers_2000k.csv";
        Random random = new Random();

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {

            // Header
            writer.write("customer_id,customer_name,email,phone,city,age,gender");
            writer.newLine();

            for (int i = 1; i <= RECORD_COUNT; i++) {

                String firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
                String lastName = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
                String name = firstName + " " + lastName;

                String email = firstName.toLowerCase() + "." + lastName.toLowerCase() + i + "@example.com";
                String phone = "9" + (100000000 + random.nextInt(900000000));

                String city = CITIES[random.nextInt(CITIES.length)];
                int age = 18 + random.nextInt(43); // 18–60
                String gender = GENDERS[random.nextInt(GENDERS.length)];

                writer.write(
                        i + "," +
                                name + "," +
                                email + "," +
                                phone + "," +
                                city + "," +
                                age + "," +
                                gender
                );
                writer.newLine();
            }
        }

        System.out.println("✅ CSV file generated: " + fileName);
    }
}
