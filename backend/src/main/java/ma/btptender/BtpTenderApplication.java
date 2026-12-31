package ma.btptender;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BtpTenderApplication {

    public static void main(String[] args) {
        SpringApplication.run(BtpTenderApplication.class, args);
    }
}
