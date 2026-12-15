package ru.severnoyesiyanieBack.review.config

import org.springframework.cloud.client.loadbalancer.LoadBalanced
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.server.ResponseStatusException
import ru.severnoyesiyanieBack.application.port.VisitOrderEvents
import ru.severnoyesiyanieBack.review.application.port.ReviewPhotos
import ru.severnoyesiyanieBack.review.application.ReviewService
import ru.severnoyesiyanieBack.review.application.port.ReviewStore
import ru.severnoyesiyanieback.security.AccountDirectoryConfiguration

@Configuration(proxyBeanMethods = false)
@Import(AccountDirectoryConfiguration::class)
class ReviewConfiguration {
    @Bean
    fun reviewPhotos(@LoadBalanced builder: RestClient.Builder): ReviewPhotos {
        val client = builder.build()
        return ReviewPhotos { photoId, clientId ->
            try {
                client.get().uri("http://file-service/internal/v1/files/{id}", photoId)
                    .retrieve().body(PhotoOwner::class.java)?.ownerId == clientId
            } catch (exception: RestClientResponseException) {
                if (exception.statusCode == HttpStatus.NOT_FOUND) false
                else throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check the review photo", exception)
            } catch (exception: RestClientException) {
                throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check the review photo", exception)
            }
        }
    }

    @Bean
    fun reviewService(store: ReviewStore, photos: ReviewPhotos, events: VisitOrderEvents): ReviewService =
        ReviewService(store, photos, events)

    private data class PhotoOwner(val ownerId: Int)
}
