package com.tyss.data.workbench.be;



import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Random;

public class CustomerCsvGenerator1 {

    private static final int RECORD_COUNT = 2000000;

    private static final String[] FIRST_NAMES = {
            "Amit","Ravi","Suresh","Rahul","Kiran",
            "Neha","Pooja","Anita","Sneha","Priya"
    };

    private static final String[] LAST_NAMES = {
            "Sharma","Verma","Patel","Reddy","Gupta",
            "Iyer","Mehta","Singh","Nair","Das"
    };

    private static final String[] CITIES = {
            "Bangalore","Mumbai","Delhi","Chennai",
            "Hyderabad","Pune","Kolkata"
    };

    private static final String[] STATES = {
            "Karnataka","Maharashtra","Delhi",
            "Tamil Nadu","Telangana","West Bengal"
    };

    private static final String[] GENDERS = {"M","F","O"};

    private static final String[] MARITAL_STATUS = {
            "Single","Married","Divorced"
    };

    private static final String[] OCCUPATIONS = {
            "Engineer","Doctor","Teacher",
            "Manager","Consultant","Developer"
    };

    private static final String[] SEGMENTS = {
            "Silver","Gold","Platinum"
    };

    private static final String[] CHANNELS = {
            "Email","SMS","Phone","App"
    };

    public static void main(String[] args) throws IOException {

        String fileName = "customers_large_dataset.csv";
        Random random = new Random();

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {

            writer.write(
                    "customer_id,first_name,last_name,customer_name,email,phone,city,state,country,zipcode," +
                            "age,gender,marital_status,occupation,company,salary,credit_score,account_balance," +
                            "customer_status,registration_date,last_login,loyalty_points,preferred_channel,is_active," +
                            "created_at,updated_at,address_line1,address_line2,nationality,customer_segment"
            );
            writer.newLine();

            for (int i = 1; i <= RECORD_COUNT; i++) {

                String firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
                String lastName = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
                String name = firstName + " " + lastName;

                String email = firstName.toLowerCase() + "." + lastName.toLowerCase() + i + "@example.com";
                String phone = "9" + (100000000 + random.nextInt(900000000));

                String city = CITIES[random.nextInt(CITIES.length)];
                String state = STATES[random.nextInt(STATES.length)];
                String country = "India";
                int zipcode = 100000 + random.nextInt(900000);

                int age = 18 + random.nextInt(43);
                String gender = GENDERS[random.nextInt(GENDERS.length)];
                String marital = MARITAL_STATUS[random.nextInt(MARITAL_STATUS.length)];
                String occupation = OCCUPATIONS[random.nextInt(OCCUPATIONS.length)];

                String company = "Company_" + random.nextInt(1000);
                int salary = 30000 + random.nextInt(200000);
                int creditScore = 300 + random.nextInt(550);

                double balance = Math.round(random.nextDouble() * 1000000) / 100.0;

                String status = random.nextBoolean() ? "ACTIVE" : "INACTIVE";

                LocalDate regDate = LocalDate.now().minusDays(random.nextInt(2000));
                LocalDate lastLogin = regDate.plusDays(random.nextInt(1000));

                int loyalty = random.nextInt(10000);
                String channel = CHANNELS[random.nextInt(CHANNELS.length)];

                int isActive = random.nextBoolean() ? 1 : 0;

                String createdAt = regDate.toString();
                String updatedAt = lastLogin.toString();

                String address1 = "Street " + random.nextInt(500);
                String address2 = "Area " + random.nextInt(200);

                String nationality = "Indian";
                String segment = SEGMENTS[random.nextInt(SEGMENTS.length)];

                writer.write(
                        i + "," +
                                firstName + "," +
                                lastName + "," +
                                name + "," +
                                email + "," +
                                phone + "," +
                                city + "," +
                                state + "," +
                                country + "," +
                                zipcode + "," +
                                age + "," +
                                gender + "," +
                                marital + "," +
                                occupation + "," +
                                company + "," +
                                salary + "," +
                                creditScore + "," +
                                balance + "," +
                                status + "," +
                                regDate + "," +
                                lastLogin + "," +
                                loyalty + "," +
                                channel + "," +
                                isActive + "," +
                                createdAt + "," +
                                updatedAt + "," +
                                address1 + "," +
                                address2 + "," +
                                nationality + "," +
                                segment
                );

                writer.newLine();
            }
        }

        System.out.println("✅ CSV generated successfully");
    }
}