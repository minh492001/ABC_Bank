package com.abc.abcbank;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@RequiredArgsConstructor
public class AbcbankApplication {

	public static void main(String[] args) {
		SpringApplication.run(AbcbankApplication.class, args);
	}
}
