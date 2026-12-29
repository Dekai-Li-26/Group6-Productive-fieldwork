package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.PageResult;
import com.lidekai.smartpool.dto.StaffBrief;
import com.lidekai.smartpool.dto.StaffRequest;
import com.lidekai.smartpool.dto.StaffView;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.entity.Staff;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.StaffMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 教练/救生员登记模块。
 * 只有管理员能新增、修改、删除；列表供管理员页面使用，在岗查询供 AI 和普通用户复用。
 */
@Service
public class StaffService {

    /** 证书到期前多少天开始提示“即将到期”。 */
    private static final long EXPIRING_SOON_DAYS = 30;

    public static final String CERT_VALID = "VALID";
    public static final String CERT_EXPIRING_SOON = "EXPIRING_SOON";
    public static final String CERT_EXPIRED = "EXPIRED";
    public static final String CERT_NONE = "NONE";

    private final StaffMapper staffMapper;
    private final PoolService poolService;

    public StaffService(StaffMapper staffMapper, PoolService poolService) {
        this.staffMapper = staffMapper;
        this.poolService = poolService;
    }

    public PageResult<StaffView> list(String keyword, String staffType, Integer onDuty,
                                      Long poolId, long page, long size) {
        String kw = keyword == null ? null : keyword.trim();
        String type = staffType == null ? null : staffType.trim();
        LambdaQueryWrapper<Staff> wrapper = new LambdaQueryWrapper<Staff>()
                .like(kw != null && !kw.isEmpty(), Staff::getName, kw)
                .eq(type != null && !type.isEmpty(), Staff::getStaffType, type)
                .eq(onDuty != null, Staff::getOnDuty, onDuty)
                .eq(poolId != null, Staff::getPoolId, poolId)
                .orderByAsc(Staff::getId);
        Page<Staff> result = staffMapper.selectPage(new Page<>(page, size), wrapper);
        Map<Long, Pool> pools = poolMap();
        List<StaffView> records = result.getRecords().stream()
                .map(staff -> toView(staff, pools))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    public List<StaffBrief> onDuty(Long poolId) {
        LambdaQueryWrapper<Staff> wrapper = new LambdaQueryWrapper<Staff>()
                .eq(Staff::getOnDuty, 1)
                .eq(poolId != null, Staff::getPoolId, poolId)
                .orderByAsc(Staff::getId);
        Map<Long, Pool> pools = poolMap();
        return staffMapper.selectList(wrapper).stream()
                .map(staff -> toBrief(staff, pools))
                .toList();
    }

    public StaffView create(StaffRequest request) {
        Staff staff = new Staff();
        apply(staff, request);
        staffMapper.insert(staff);
        return toView(staff, poolMap());
    }

    public StaffView update(long id, StaffRequest request) {
        Staff staff = staffMapper.selectById(id);
        if (staff == null) {
            throw new BusinessException(404, "人员不存在");
        }
        apply(staff, request);
        staffMapper.updateById(staff);
        return toView(staff, poolMap());
    }

    public void delete(long id) {
        Staff staff = staffMapper.selectById(id);
        if (staff == null) {
            throw new BusinessException(404, "人员不存在");
        }
        staffMapper.deleteById(id);
    }

    private void apply(Staff staff, StaffRequest request) {
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        String name = request.name() == null ? null : request.name().trim();
        if (name == null || name.isEmpty()) {
            throw new BusinessException(400, "姓名不能为空");
        }
        String staffType = request.staffType() == null ? null : request.staffType().trim();
        if (!Constants.STAFF_TYPE_COACH.equals(staffType)
                && !Constants.STAFF_TYPE_LIFEGUARD.equals(staffType)) {
            throw new BusinessException(400, "人员类型只能是教练或救生员");
        }
        Integer onDuty = request.onDuty() == null ? 0 : request.onDuty();
        if (onDuty != 0 && onDuty != 1) {
            throw new BusinessException(400, "在岗状态只能为 0 或 1");
        }
        if (request.poolId() != null) {
            poolService.getRequired(request.poolId());
        }
        staff.setName(name);
        staff.setStaffType(staffType);
        staff.setPhone(blankToNull(request.phone()));
        staff.setCertNo(blankToNull(request.certNo()));
        staff.setCertExpiry(parseDate(request.certExpiry()));
        staff.setPoolId(request.poolId());
        staff.setOnDuty(onDuty);
    }

    private Map<Long, Pool> poolMap() {
        return poolService.list().stream()
                .collect(Collectors.toMap(Pool::getId, Function.identity()));
    }

    private StaffView toView(Staff staff, Map<Long, Pool> pools) {
        Pool pool = staff.getPoolId() == null ? null : pools.get(staff.getPoolId());
        return new StaffView(
                staff.getId(),
                staff.getName(),
                staff.getStaffType(),
                staff.getPhone(),
                staff.getCertNo(),
                staff.getCertExpiry() == null ? null : staff.getCertExpiry().toString(),
                staff.getPoolId(),
                pool == null ? null : pool.getPoolNo(),
                pool == null ? null : pool.getName(),
                staff.getOnDuty(),
                certStatus(staff.getCertExpiry())
        );
    }

    private StaffBrief toBrief(Staff staff, Map<Long, Pool> pools) {
        Pool pool = staff.getPoolId() == null ? null : pools.get(staff.getPoolId());
        return new StaffBrief(
                staff.getId(),
                staff.getName(),
                staff.getStaffType(),
                staff.getPoolId(),
                pool == null ? null : pool.getPoolNo(),
                pool == null ? null : pool.getName()
        );
    }

    private String certStatus(LocalDate expiry) {
        if (expiry == null) {
            return CERT_NONE;
        }
        LocalDate today = LocalDate.now();
        if (expiry.isBefore(today)) {
            return CERT_EXPIRED;
        }
        if (!expiry.isAfter(today.plusDays(EXPIRING_SOON_DAYS))) {
            return CERT_EXPIRING_SOON;
        }
        return CERT_VALID;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException(400, "证书有效期格式应为 yyyy-MM-dd");
        }
    }
}
