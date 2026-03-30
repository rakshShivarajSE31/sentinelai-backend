// package com.sentinelai.sentinelai_backend;

// import org.springframework.boot.SpringApplication;
// import org.springframework.boot.autoconfigure.SpringBootApplication;
// import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
// import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;



// @SpringBootApplication(exclude = {
//     DataSourceAutoConfiguration.class,
//     HibernateJpaAutoConfiguration.class
// })
// public class SentinelaiBackendApplication {
//     public static void main(String[] args) {
//         SpringApplication.run(SentinelaiBackendApplication.class, args);
//     }
// }

package com.sentinelai.sentinelai_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SentinelaiBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(SentinelaiBackendApplication.class, args);
    }
}