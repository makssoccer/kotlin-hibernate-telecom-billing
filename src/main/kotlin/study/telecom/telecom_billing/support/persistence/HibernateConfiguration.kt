package study.telecom.telecom_billing.support.persistence

import org.hibernate.SessionFactory
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
import org.springframework.context.annotation.Bean
import org.springframework.orm.jpa.hibernate.LocalSessionFactoryBuilder
import study.telecom.telecom_billing.TelecomBillingApplication
import javax.sql.DataSource

@org.springframework.context.annotation.Configuration(proxyBeanMethods = false)
class HibernateConfiguration {
    @Bean(destroyMethod = "close")
    @DependsOnDatabaseInitialization
    fun sessionFactory(dataSource: DataSource): SessionFactory =
        LocalSessionFactoryBuilder(dataSource)
            .scanPackages(TelecomBillingApplication::class.java.packageName)
            .setProperty("hibernate.hbm2ddl.auto", "validate")
            .setProperty("hibernate.show_sql", "true")
            .buildSessionFactory()
}
