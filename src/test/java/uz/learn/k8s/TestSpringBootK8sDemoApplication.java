package uz.learn.k8s;

import org.springframework.boot.SpringApplication;

public class TestSpringBootK8sDemoApplication {

	public static void main(String[] args) {
		SpringApplication.from(SpringBootK8sDemoApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
