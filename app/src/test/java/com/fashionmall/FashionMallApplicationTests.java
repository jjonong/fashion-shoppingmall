package com.fashionmall;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** 앱이 뜨고 테스트 DB(fashion_mall_test)에 붙는지 확인 */
@SpringBootTest
@ActiveProfiles("test")
class FashionMallApplicationTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private SqlSessionFactory sqlSessionFactory;

	@Test
	void 테스트_DB에_스키마와_기초_데이터가_있다() {
		assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("fashion_mall_test");
		Integer tables = jdbc.queryForObject(
				"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
		assertThat(tables).isEqualTo(103);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product", Integer.class)).isEqualTo(66);
	}

	@Test
	void MyBatis_설정이_적용된다() {
		assertThat(sqlSessionFactory.getConfiguration().isMapUnderscoreToCamelCase()).isTrue();
	}

}
