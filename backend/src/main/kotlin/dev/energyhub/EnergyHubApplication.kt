package dev.energyhub

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class EnergyHubApplication

fun main(args: Array<String>) {
    runApplication<EnergyHubApplication>(*args)
}
