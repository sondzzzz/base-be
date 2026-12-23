package com.viettel.erp.common.config.database;

import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;

/**
 * Datasource Oracle + JPA. Mọi key cấu hình nằm dưới tiền tố {@code config-prefix.erp-database}
 * (xem {@code application.yaml} và {@code config/base-config-oracle.properties}):
 * <pre>
 *   &lt;prefix&gt;.spring.datasource.*          url, username, password, driver-class-name
 *   &lt;prefix&gt;.spring.datasource.hikari.*   cấu hình pool
 *   &lt;prefix&gt;.spring.jpa.*                 cấu hình Hibernate
 * </pre>
 */
@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = DatasourceErpConfig.BASE_PACKAGE,
        entityManagerFactoryRef = "erpEntityManager",
        transactionManagerRef = "erpTransactionManager"
)
@RequiredArgsConstructor
public class DatasourceErpConfig {

    static final String BASE_PACKAGE = "com.viettel.erp";

    private final Environment environment;

    @Value("${config-prefix.erp-database}")
    private String prefix;

    @Bean
    @Primary
    public DataSource erpDataSource() {
        DataSourceProperties baseProps = Binder.get(this.environment)
                .bind(this.prefix + ".spring.datasource", DataSourceProperties.class)
                .orElseGet(DataSourceProperties::new);

        HikariDataSource ds = baseProps.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();

        // Bind toàn bộ hikari.* (kể cả data-source-properties.oracle.*): thêm key mới trong file config là có hiệu lực
        Binder.get(this.environment)
                .bind(this.prefix + ".spring.datasource.hikari", Bindable.ofInstance(ds));

        return ds;
    }

    @Bean(name = "erpEntityManager")
    @Primary
    public LocalContainerEntityManagerFactoryBean erpEntityManager() {
        JpaProperties jpaProperties = Binder.get(this.environment)
                .bind(this.prefix + ".spring.jpa", JpaProperties.class)
                .orElseGet(JpaProperties::new);

        HibernateJpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        vendorAdapter.setShowSql(jpaProperties.isShowSql());
        vendorAdapter.setGenerateDdl(jpaProperties.isGenerateDdl());
        if (jpaProperties.getDatabase() != null) {
            vendorAdapter.setDatabase(jpaProperties.getDatabase());
        }
        if (jpaProperties.getDatabasePlatform() != null) {
            vendorAdapter.setDatabasePlatform(jpaProperties.getDatabasePlatform());
        }

        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(this.erpDataSource());
        em.setPackagesToScan(BASE_PACKAGE);
        em.setJpaVendorAdapter(vendorAdapter);
        em.setJpaPropertyMap(jpaProperties.getProperties());
        return em;
    }

    @Bean
    @Primary
    public PlatformTransactionManager erpTransactionManager() {
        JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(this.erpEntityManager().getObject());
        return tm;
    }
}
