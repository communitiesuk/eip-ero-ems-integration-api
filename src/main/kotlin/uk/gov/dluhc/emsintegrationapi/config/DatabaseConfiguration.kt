package uk.gov.dluhc.emsintegrationapi.config

import com.zaxxer.hikari.HikariDataSource
import jakarta.persistence.EntityManagerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.jdbc.DataSourceBuilder
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.transaction.PlatformTransactionManager
import uk.gov.dluhc.emsintegrationapi.config.database.ReplicaAwareTransactionManager
import uk.gov.dluhc.emsintegrationapi.config.database.TransactionRoutingDataSource
import javax.sql.DataSource

/**
 * This config sets up two DB connection pools for two DataSources - one read-only and one read-write, and
 * integrates them into JPA to be used according to the transaction type.
 * Both pools are bound to the spring.datasource.hikari.* properties.
 * This is necessary to use both the reader and writer Aurora instances. (The AWS Advanced JDBC Wrapper's
 * readWriteSplitting plugin could replace this in future, but it is not currently used.)
 */
@Configuration
class DatabaseConfiguration(
    private val dataSourceProperties: DataSourceProperties
) {

    @Bean
    @Primary
    fun dataSource(
        @Qualifier("readWriteDataSource") readWriteDataSource: DataSource,
        @Qualifier("readOnlyDataSource") readOnlyDataSource: DataSource
    ): TransactionRoutingDataSource = TransactionRoutingDataSource(
        readWriteDataSource,
        readOnlyDataSource
    )

    @Bean
    @Qualifier("readWriteDataSource")
    @ConfigurationProperties(prefix = "spring.datasource.hikari")
    fun readWriteDataSource(): HikariDataSource = createDataSource(
        requireNotNull(dataSourceProperties.url) {
            "Database URL must be configured via spring.datasource.url property"
        }
    ) as HikariDataSource

    @Bean
    @Qualifier("readOnlyDataSource")
    @ConfigurationProperties(prefix = "spring.datasource.hikari")
    fun readOnlyDataSource(
        @Value("\${spring.datasource.readOnlyUrl}") readOnlyUrl: String
    ): HikariDataSource = createDataSource(readOnlyUrl) as HikariDataSource

    @Bean
    @Primary
    fun transactionManager(
        emf: EntityManagerFactory,
        dataSource: TransactionRoutingDataSource
    ): PlatformTransactionManager = ReplicaAwareTransactionManager(JpaTransactionManager(emf), dataSource)

    fun createDataSource(url: String): DataSource =
        DataSourceBuilder.create(dataSourceProperties.classLoader)
            .type(dataSourceProperties.type)
            .driverClassName(dataSourceProperties.determineDriverClassName())
            .username(dataSourceProperties.determineUsername())
            .password(dataSourceProperties.determinePassword())
            .url(url)
            .build()
}
