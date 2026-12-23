package com.viettel.erp.inventory;

import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test minh họa 2 bẫy phổ biến của {@code @Transactional} trong Spring:
 * <ol>
 *   <li>Gọi nội bộ trong cùng class (self-invocation) không đi qua AOP proxy nên không mở transaction.</li>
 *   <li>Checked exception mặc định không kích hoạt rollback trừ khi khai báo {@code rollbackFor}.</li>
 * </ol>
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "oracle.it", matches = "true")
@Import(TransactionalPitfallDemoTest.DemoConfig.class)
class TransactionalPitfallDemoTest {

    @Autowired
    private PitfallDemoService demoService;
    @Autowired
    private WarehouseRepository warehouseRepository;

    @BeforeEach
    void setUp() {
        this.warehouseRepository.deleteAll();
    }

    @Test
    void selfInvocation_khongDiQuaProxy_khongRollback() {
        assertThatThrownBy(() -> this.demoService.outerWithoutTransactional("WH_SELF"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("self-invocation");

        // Vì gọi this.innerWithTransactional(...) bỏ qua Spring proxy nên bản ghi đã bị commit, không rollback
        assertThat(this.warehouseRepository.existsByWarehouseCode("WH_SELF")).isTrue();
    }

    @Test
    void checkedException_macDinhKhongRollback() {
        assertThatThrownBy(() -> this.demoService.saveAndThrowCheckedWithoutRollbackFor("WH_CHECKED_NO_RB"))
                .isInstanceOf(CheckedDemoException.class);

        // Checked exception mặc định KHÔNG rollback
        assertThat(this.warehouseRepository.existsByWarehouseCode("WH_CHECKED_NO_RB")).isTrue();
    }

    @Test
    void checkedException_coRollbackFor_rollbackThanhCong() {
        assertThatThrownBy(() -> this.demoService.saveAndThrowCheckedWithRollbackFor("WH_CHECKED_RB"))
                .isInstanceOf(CheckedDemoException.class);

        // Khi khai báo rollbackFor = Exception.class thì rollback đúng như mong đợi
        assertThat(this.warehouseRepository.existsByWarehouseCode("WH_CHECKED_RB")).isFalse();
    }

    static class CheckedDemoException extends Exception {
        CheckedDemoException(String message) {
            super(message);
        }
    }

    static class PitfallDemoService {

        private final WarehouseRepository warehouseRepository;

        PitfallDemoService(WarehouseRepository warehouseRepository) {
            this.warehouseRepository = warehouseRepository;
        }

        public void outerWithoutTransactional(String code) {
            // Self-invocation: gọi trực tiếp qua "this", KHÔNG đi qua Spring AOP proxy
            this.innerWithTransactional(code);
        }

        @Transactional
        public void innerWithTransactional(String code) {
            this.saveWarehouse(code);
            throw new RuntimeException("Lỗi minh họa self-invocation");
        }

        @Transactional
        public void saveAndThrowCheckedWithoutRollbackFor(String code) throws CheckedDemoException {
            this.saveWarehouse(code);
            throw new CheckedDemoException("Checked exception mặc định không rollback");
        }

        @Transactional(rollbackFor = Exception.class)
        public void saveAndThrowCheckedWithRollbackFor(String code) throws CheckedDemoException {
            this.saveWarehouse(code);
            throw new CheckedDemoException("Checked exception có rollbackFor");
        }

        private void saveWarehouse(String code) {
            Warehouse w = new Warehouse();
            w.setWarehouseCode(code);
            w.setName("Kho minh họa " + code);
            w.setStatus("ACTIVE");
            w.setCreatedDate(LocalDateTime.now());
            this.warehouseRepository.saveAndFlush(w);
        }
    }

    @TestConfiguration
    static class DemoConfig {
        @Bean
        PitfallDemoService pitfallDemoService(WarehouseRepository warehouseRepository) {
            return new PitfallDemoService(warehouseRepository);
        }
    }
}
