package com.airedis.dao.mapper;

import com.airedis.entity.Sensor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface SensorMapper {

    @Select("SELECT * FROM sensor ORDER BY sensor_id")
    List<Sensor> findAll();

    @Select("SELECT * FROM sensor WHERE metric = #{metric}")
    Sensor findByMetric(@Param("metric") String metric);
}
