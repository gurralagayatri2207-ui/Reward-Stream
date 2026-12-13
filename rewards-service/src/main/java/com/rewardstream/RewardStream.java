package com.rewardstream;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootApplication
@EnableScheduling
public class RewardStream {
    static {
        // Use a portable JDBC session zone even on hosts with legacy zone aliases.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
    }

    public static void main(String[] args) {
        SpringApplication.run(RewardStream.class, args);
    }

    @Value("${db.user}") String user;
    @Value("${db.password}") String password;

    @Bean @Primary
    HikariDataSource purchases(@Value("${db.tx}") String url) {
        return connect(url, "transactions/db/migration");
    }

    @Bean
    HikariDataSource rewards(@Value("${db.rw}") String url) {
        return connect(url, "db/migration");
    }

    private HikariDataSource connect(String url, String location) {
        var pool = new HikariDataSource();
        pool.setJdbcUrl(url);
        pool.setUsername(user);
        pool.setPassword(password);
        pool.setConnectionTimeout(5000);
        try {
            Flyway.configure().dataSource(pool).locations("classpath:" + location).load().migrate();
            return pool;
        } catch (RuntimeException failure) {
            pool.close();
            throw failure;
        }
    }

    @Bean
    Stores stores(HikariDataSource purchases, @org.springframework.beans.factory.annotation.Qualifier("rewards") HikariDataSource rewards) {
        return new Stores(new Store(purchases), new Store(rewards));
    }
}

record Stores(Store tx, Store rw) {}

class Store extends JdbcTemplate {
    final TransactionTemplate atomic;

    Store(HikariDataSource pool) {
        super(pool);
        atomic = new TransactionTemplate(new DataSourceTransactionManager(pool));
        atomic.setTimeout(15);
    }

    void serialize(String key) {
        query("select pg_advisory_xact_lock(hashtextextended(?,0))", rs -> { }, key);
    }
}
