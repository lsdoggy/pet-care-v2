package com.petcare.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
class BackendApplication {
    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<BackendApplication>(*args)
        }
    }
}
