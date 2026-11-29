package com.petcare.backend.auth

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor

@Configuration
class AccessLinkConfig {
    @Bean(defaultCandidate = false)
    fun accessLinkExecutor(): ThreadPoolTaskExecutor {
        val executor = ThreadPoolTaskExecutor()
        executor.setCorePoolSize(2)
        executor.setMaxPoolSize(2)
        executor.setQueueCapacity(32)
        executor.setThreadNamePrefix("access-link-")
        return executor
    }
}
