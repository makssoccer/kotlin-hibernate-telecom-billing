package study.telecom.warehouse.support.persistence

import javax.sql.DataSource
import org.hibernate.SessionFactory
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.orm.jpa.hibernate.LocalSessionFactoryBuilder
import study.telecom.warehouse.WarehouseServiceApplication

@Configuration(proxyBeanMethods = false)
class HibernateConfiguration {
    @Bean(destroyMethod = "close")
    @DependsOnDatabaseInitialization
    fun sessionFactory(dataSource: DataSource): SessionFactory =
        LocalSessionFactoryBuilder(dataSource)
            .scanPackages(WarehouseServiceApplication::class.java.packageName)
            .setProperty("hibernate.hbm2ddl.auto", "validate")
            .buildSessionFactory()
}
