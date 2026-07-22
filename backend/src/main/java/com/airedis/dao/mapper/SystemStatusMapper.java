package com.airedis.dao.mapper;

import com.airedis.entity.SystemStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface SystemStatusMapper {

    @Insert("INSERT INTO system_status (dispatch_id, wheel_temp, temp, hum, baro_pressure, rainfall, vis, vib, tilt, magnet_close, smoke, flame, record_time) " +
            "VALUES (#{dispatchId}, #{wheelTemp}, #{temp}, #{hum}, #{baroPressure}, #{rainfall}, #{vis}, #{vib}, #{tilt}, #{magnetClose}, #{smoke}, #{flame}, NOW())")
    int insert(SystemStatus status);

    @Select("SELECT * FROM system_status WHERE dispatch_id = #{dispatchId}")
    SystemStatus findByDispatchId(@Param("dispatchId") Integer dispatchId);
}
