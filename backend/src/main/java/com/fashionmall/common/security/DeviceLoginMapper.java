package com.fashionmall.common.security;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.security.DeviceLogin.Device;

/** 운영자 세션·브랜드 관리자 세션 (모양이 같은 두 표, resources/mapper/common/DeviceLoginMapper.xml) */
@Mapper
public interface DeviceLoginMapper {

	/** 끊기지 않고 기한이 남은 기기 */
	Device findByToken(@Param("desk") Desk desk, @Param("hash") String hash, @Param("now") LocalDateTime now);

	Device findAlive(@Param("desk") Desk desk, @Param("userId") String userId, @Param("no") int no, @Param("now") LocalDateTime now);

	List<Device> findDevices(@Param("desk") Desk desk, @Param("userId") String userId, @Param("now") LocalDateTime now);

	boolean isAlive(@Param("desk") Desk desk, @Param("userId") String userId, @Param("no") int no);

	void insert(@Param("desk") Desk desk, @Param("userId") String userId, @Param("hash") String hash, @Param("name") String name,
			@Param("ip") String ip, @Param("now") LocalDateTime now, @Param("expiresAt") LocalDateTime expiresAt, @Param("actor") String actor);

	int rotate(@Param("desk") Desk desk, @Param("userId") String userId, @Param("no") int no, @Param("old") String old,
			@Param("hash") String hash, @Param("name") String name, @Param("ip") String ip, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	int revoke(@Param("desk") Desk desk, @Param("userId") String userId, @Param("no") int no, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	int revokeAll(@Param("desk") Desk desk, @Param("userId") String userId, @Param("keepNo") Integer keepNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);
}
