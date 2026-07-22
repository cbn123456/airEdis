package com.airedis.service;

import com.airedis.config.MqttConfig;
import com.airedis.dao.mapper.*;
import com.airedis.entity.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class DispatchService {

    @Autowired private UserMapper userMapper;
    @Autowired private FlightMapper flightMapper;
    @Autowired private DispatchRecordMapper dispatchRecordMapper;
    @Autowired private SystemStatusMapper systemStatusMapper;
    @Autowired private AlertEventMapper alertEventMapper;
    @Autowired private SensorMapper sensorMapper;
    @Autowired private SensorDataMapper sensorDataMapper;
    @Autowired private FlightLogMapper flightLogMapper;
    @Autowired private AircraftService aircraftService;
    @Autowired private MqttConfig mqttConfig;

    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ========== 登录 ==========
    public Map<String, Object> login(String engineerId, String password) {
        Map<String, Object> r = new HashMap<>();
        User op = userMapper.findByEngineerIdAndPassword(engineerId, password);
        if (op != null && op.getIsActive() == 1) {
            aircraftService.setCurrentOperator(op);
            r.put("success", true);
            r.put("operator", Map.of("userId", op.getUserId(), "realName", op.getRealName(),
                "role", op.getRole(), "engineerId", op.getEngineerId()));
            mqttConfig.sendCommand("REMOTE_AUTH", op.getRealName());
        } else {
            r.put("success", false); r.put("message", "执照号或密码错误");
        }
        return r;
    }

    public Map<String, Object> logout() {
        aircraftService.logoutOperator();
        return Map.of("success", true);
    }

    // ========== 航班 ==========
    public List<Map<String, Object>> getFlights() {
        List<Map<String, Object>> raw = flightMapper.findActiveFlights();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("id", row.get("id"));
            f.put("aircraftId", row.get("aircraftId"));
            f.put("flight", row.get("flightNum"));
            f.put("tail", row.get("tail"));
            f.put("type", row.get("model"));
            f.put("route", icaoName((String)row.get("dep")) + " → " + icaoName((String)row.get("arr")));
            f.put("plan", row.get("scheduledTime") != null ? row.get("scheduledTime").toString().substring(0,16) : "");
            String st = (String)row.get("status");
            f.put("status", "SCHEDULED".equals(st) ? "已安排" : st);
            list.add(f);
        }
        return list;
    }

    public Map<String, Object> addFlight(Map<String, Object> body) {
        Map<String, Object> r = new HashMap<>();
        try {
            flightMapper.insertFlight((String)body.get("flightNum"),
                Integer.parseInt(body.get("aircraftId").toString()),
                (String)body.get("dep"), (String)body.get("arr"),
                (String)body.get("scheduledTime"));
            r.put("success", true);
        } catch (Exception e) { r.put("success", false); r.put("message", e.getMessage()); }
        return r;
    }

    public List<Map<String, Object>> getAircrafts() { return flightMapper.findAllAircrafts(); }

    // ========== 放行检测 ==========
    @Transactional
    public Map<String, Object> startDispatch(int deviceId, int flightId, int aircraftId, int opId) {
        Map<String, Object> result = new HashMap<>();
        String now = LocalDateTime.now().format(dtf);

        // 1. 插入 dispatch_record (PENDING)
        DispatchRecord rec = DispatchRecord.builder()
            .flightId(flightId).aircraftId(aircraftId).opId(opId).status("PENDING").build();
        dispatchRecordMapper.insert(rec);
        int dispatchId = rec.getDispatchId();

        // 2. 从 sensordata 取最新值 → 写入 system_status
        int wheelTemp = getLatestVal("brake_temp");
        double temp = (double)getLatestVal("amb_temp");
        double hum = (double)getLatestVal("hum");
        int baro = getLatestVal("baro_pressure");
        int rainfall = getLatestVal("rainfall");
        int vis = getLatestVal("vis");
        int vib = getLatestVal("vib");
        int tilt = getLatestVal("tilt");
        int magnetClose = getLatestVal("magnet_close");
        int smoke = getLatestVal("smoke");
        int flame = getLatestVal("flame");

        SystemStatus status = SystemStatus.builder()
            .dispatchId(dispatchId).wheelTemp(wheelTemp).temp(temp).hum(hum)
            .baroPressure(baro).rainfall(rainfall).vis(vis)
            .vib(vib).tilt(tilt).magnetClose(magnetClose).smoke(smoke).flame(flame).build();
        systemStatusMapper.insert(status);

        // 3. 读取阈值 → 逐项比对 (sensor_id<=11, 排除W601等辅助传感器)
        List<Sensor> thresholds = sensorMapper.findAll();
        thresholds.removeIf(s -> s.getSensorId() > 11);
        List<Map<String, Object>> items = new ArrayList<>();
        int pass = 0, fail = 0;
        List<String> failNames = new ArrayList<>();

        for (Sensor th : thresholds) {
            double val = getSensorVal(status, th.getMetric());
            double low = th.getNormalLow(), high = th.getNormalHigh();
            boolean ok;
            if (low == high) ok = (val == low);
            else if ("rainfall".equals(th.getMetric())) ok = val >= low;
            else ok = val >= low && val <= high;

            if (ok) pass++; else { fail++; failNames.add(th.getSensorName()); }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("metric", th.getMetric()); item.put("name", th.getSensorName());
            item.put("group", getGroup(th.getMetric()));
            item.put("value", val); item.put("low", low); item.put("high", high);
            item.put("status", ok ? "PASS" : "FAIL");
            items.add(item);

            if (!ok) {
                alertEventMapper.insert(AlertEvent.builder()
                    .sensorId(th.getSensorId()).alertMetric(th.getMetric())
                    .alertValue((int)val).alertType(val > high ? "OVER" : "BELOW").status("ACTIVE").build());
            }
        }

        boolean allPass = (fail == 0);
        String finalStatus = allPass ? "PASS" : "FAIL";
        dispatchRecordMapper.updateStatus(dispatchId, finalStatus);

        if (!allPass) {
            mqttConfig.sendCommand("BUZZER_ON", String.join(",", failNames));
        }

        result.put("success", allPass);
        result.put("dispatchId", dispatchId);
        result.put("releaseStatus", finalStatus);
        result.put("checkItems", items);
        result.put("passCount", pass); result.put("failCount", fail);
        result.put("totalCount", pass+fail);
        result.put("failReasons", failNames);
        result.put("riskLevel", allPass ? "GREEN" : (fail>=3 ? "ORANGE" : "YELLOW"));
        User op = userMapper.findById(opId);
        result.put("operator", op != null ? op.getRealName() : "未知");
        result.put("time", now);
        return result;
    }

    // ========== 确认放行 ==========
    @Transactional
    public Map<String, Object> confirmDispatch(int dispatchId) {
        Map<String, Object> r = new HashMap<>();
        DispatchRecord rec = dispatchRecordMapper.findById(dispatchId);
        if (rec == null) { r.put("success",false); r.put("message","记录不存在"); return r; }
        if (!"PASS".equals(rec.getStatus())) { r.put("success",false); r.put("message","只有PASS状态才能确认"); return r; }

        dispatchRecordMapper.confirm(dispatchId);
        flightMapper.updateStatus(rec.getFlightId(), "已放行");

        // 插入 flight_log
        flightLogMapper.insert(FlightLog.builder()
            .dispatchId(dispatchId).aircraftId(rec.getAircraftId()).flightId(rec.getFlightId())
            .landingCount(1).remarks("系统自动记录").build());

        // MQTT舵机打开 + 2s重发
        final int myGen = mqttConfig.getServoGeneration();
        mqttConfig.sendCommand("SERVO_OPEN", "放行确认");
        new Thread(() -> {
            try { Thread.sleep(2000); } catch (InterruptedException e) {}
            mqttConfig.sendCommand("SERVO_OPEN", "放行确认(重发)");
        }).start();
        // 10s后关闭 (代际保护)
        new Thread(() -> {
            try { Thread.sleep(10000); } catch (InterruptedException e) {}
            if (mqttConfig.getServoGeneration() == myGen)
                mqttConfig.sendCommand("SERVO_CLOSE", "自动关闭");
        }).start();

        r.put("success", true); r.put("message", "放行已确认，舵机打开");
        r.put("confirmedAt", LocalDateTime.now().format(dtf));
        return r;
    }

    // ========== 查记录 ==========
    public List<DispatchRecord> getRecords() { return dispatchRecordMapper.findRecent(50); }

    // ========== 传感器历史 ==========
    public List<Map<String, Object>> getSensorHistory(String metric, int minutes) {
        List<SensorData> data = sensorDataMapper.findHistory(metric, minutes);
        List<Map<String, Object>> list = new ArrayList<>();
        for (SensorData d : data) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", d.getValue());
            m.put("time", d.getRecordTime() != null ? d.getRecordTime().toString() : "");
            list.add(m);
        }
        return list;
    }

    // ========== 工具 ==========
    private int getLatestVal(String metric) {
        try { SensorData d = sensorDataMapper.findLatestByMetric(metric); return d != null ? d.getValue().intValue() : 0; }
        catch (Exception e) { return 0; }
    }

    private double getSensorVal(SystemStatus s, String metric) {
        switch (metric) {
            case "brake_temp": return s.getWheelTemp(); case "amb_temp": return s.getTemp();
            case "hum": return s.getHum(); case "baro_pressure": return s.getBaroPressure();
            case "rainfall": return s.getRainfall(); case "vis": return s.getVis();
            case "vib": return s.getVib(); case "tilt": return s.getTilt();
            case "magnet_close": return s.getMagnetClose(); case "smoke": return s.getSmoke();
            case "flame": return s.getFlame(); default: return 0;
        }
    }

    private String getGroup(String metric) {
        switch (metric) {
            case "brake_temp": case "amb_temp": case "hum": case "baro_pressure": case "rainfall": case "vis":
                return "环境组";
            case "vib": case "tilt": case "magnet_close":
                return "机械组";
            case "smoke": case "flame":
                return "安防组";
            default: return "其他";
        }
    }

    private String icaoName(String icao) {
        switch (icao) {
            case "ZBAA": return "北京首都"; case "ZBAD": return "北京大兴";
            case "ZSSS": return "上海虹桥"; case "ZSPD": return "上海浦东";
            case "ZGGG": return "广州白云"; case "ZGSZ": return "深圳宝安";
            case "ZUUU": return "成都双流"; case "ZUCK": return "重庆江北";
            case "ZLXY": return "西安咸阳"; case "ZJSY": return "三亚凤凰";
            default: return icao;
        }
    }
}
