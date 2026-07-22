package com.airedis.dao.mapper;

import com.airedis.entity.AlertEvent;
import org.apache.ibatis.annotations.*;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface AlertEventMapper {

    @Insert("INSERT INTO alert_event (sensor_id, alert_metric, alert_value, alert_type, status, event_time) " +
            "VALUES (#{sensorId}, #{alertMetric}, #{alertValue}, #{alertType}, #{status}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "alertId")
    int insert(AlertEvent event);

    @Select("SELECT * FROM alert_event WHERE status = 'ACTIVE' ORDER BY event_time DESC")
    List<AlertEvent> findActive();

    @Update("UPDATE alert_event SET status = 'RESOLVED', resolve_time = NOW() WHERE alert_id = #{alertId}")
    int resolve(@Param("alertId") Integer alertId);
}
