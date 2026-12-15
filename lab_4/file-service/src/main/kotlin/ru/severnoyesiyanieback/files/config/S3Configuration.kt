package ru.severnoyesiyanieback.files.config

import java.net.URI
import java.time.Duration
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client

@Configuration(proxyBeanMethods = false)
class S3Configuration {
    @Bean
    fun s3Client(
        @Value("\${app.s3.endpoint:}") endpoint: String,
        @Value("\${app.s3.region:us-east-1}") region: String,
        credentials: ObjectProvider<AwsCredentialsProvider>
    ): S3Client = S3Client.builder()
        .region(Region.of(region))
        .overrideConfiguration { config -> config.apiCallTimeout(Duration.ofSeconds(30)) }
        .apply {
            if (endpoint.isNotBlank()) endpointOverride(URI.create(endpoint)).forcePathStyle(true)
            credentials.ifAvailable?.let(::credentialsProvider)
        }
        .build()
}
