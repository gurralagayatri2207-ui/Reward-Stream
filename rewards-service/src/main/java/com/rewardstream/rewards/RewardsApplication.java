package com.rewardstream.rewards;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class RewardsApplication {

    public static void main(String[] args) {
        // Store and exchange all timestamps in UTC, independent of the host time zone.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(RewardsApplication.class, args);
    }
}
