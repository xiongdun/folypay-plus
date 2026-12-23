package com.folypay.credit.admin.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.admin.domain.CreditAdminCommand;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.mapper.CreditAdminCommandMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.function.Supplier;

/**
 * 专用命令的幂等执行边界：首次命令与结果回执在同一事务提交，重复请求号只返回首次结果。
 */
@Service
public class CreditAdminCommandExecutor {

    private final CreditAdminCommandMapper commandMapper;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate transactionTemplate;

    public CreditAdminCommandExecutor(CreditAdminCommandMapper commandMapper, JsonMapper jsonMapper,
                                      PlatformTransactionManager transactionManager) {
        this.commandMapper = commandMapper;
        this.jsonMapper = jsonMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 在本地事务内执行一次业务命令并保存结果；同一 requestId 重放不再执行 action。
     *
     * @param requestId 客户端请求号
     * @param commandType 专用命令类型
     * @param businessId 业务主键
     * @param actorId 当前操作者
     * @param payload 参与幂等指纹的命令参数
     * @param action 真正领域动作
     * @return 首次或重放的统一回执
     */
    public CreditCommandReceiptVo execute(String requestId, String commandType, Long businessId,
                                          String actorId, Object payload, Supplier<Object> action) {
        String id = requireText(requestId, "requestId", 128);
        String type = requireText(commandType, "commandType", 64);
        String actor = requireText(actorId, "actorId", 128);
        String fingerprint = fingerprint(type, businessId, payload);
        try {
            CreditCommandReceiptVo receipt = transactionTemplate.execute(status -> {
                CreditAdminCommand existing = findByRequestId(id);
                if (existing != null) {
                    return replay(existing, fingerprint);
                }
                Object result = action.get();
                String resultJson = serialize(result);
                LocalDateTime now = LocalDateTime.now();
                CreditAdminCommand command = new CreditAdminCommand();
                command.setRequestId(id);
                command.setCommandType(type);
                command.setBusinessId(businessId);
                command.setActorId(actor);
                command.setRequestHash(fingerprint);
                command.setStatus("SUCCESS");
                command.setResultJson(resultJson);
                command.setCreateTime(now);
                command.setUpdateTime(now);
                commandMapper.insert(command);
                return receipt(command, result, false, "执行成功");
            });
            if (receipt == null) {
                throw new ServiceException("命令事务未返回回执");
            }
            return receipt;
        } catch (DuplicateKeyException exception) {
            CreditAdminCommand existing = findByRequestId(id);
            if (existing != null) {
                return replay(existing, fingerprint);
            }
            throw new ServiceException("同一请求号正在处理，请使用原请求号查询/重试");
        }
    }

    /**
     * 仅供复核申请创建等内部包装使用，返回 action 的原始结果；重复时从回执反序列化。
     */
    public Object executeResult(String requestId, String commandType, Long businessId,
                                String actorId, Object payload, Supplier<Object> action) {
        return execute(requestId, commandType, businessId, actorId, payload, action).getResult();
    }

    private CreditAdminCommand findByRequestId(String requestId) {
        return commandMapper.lambda().eq(CreditAdminCommand::getRequestId, requestId).one();
    }

    private CreditCommandReceiptVo replay(CreditAdminCommand existing, String fingerprint) {
        if (!fingerprint.equals(existing.getRequestHash())) {
            throw new ServiceException("同一请求号已用于不同的命令或参数，请使用新的请求号");
        }
        Object result = deserialize(existing.getResultJson());
        return receipt(existing, result, true, "重复请求，返回首次处理结果");
    }

    private CreditCommandReceiptVo receipt(CreditAdminCommand command, Object result,
                                           boolean replay, String message) {
        CreditCommandReceiptVo vo = new CreditCommandReceiptVo();
        vo.setRequestId(command.getRequestId());
        vo.setCommandType(command.getCommandType());
        vo.setBusinessId(command.getBusinessId());
        vo.setStatus(command.getStatus());
        vo.setActorId(command.getActorId());
        vo.setIdempotentReplay(replay);
        vo.setMessage(message);
        vo.setResult(result);
        return vo;
    }

    private String fingerprint(String commandType, Long businessId, Object payload) {
        String value = commandType + "|" + (businessId == null ? "" : businessId) + "|" + serialize(payload);
        return EncryptUtils.encryptBySha256(value);
    }

    private String serialize(Object value) {
        return jsonMapper.writer()
            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(value);
    }

    private Object deserialize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return jsonMapper.readValue(value, Object.class);
        } catch (RuntimeException exception) {
            return value;
        }
    }

    private static String requireText(String value, String name, int max) {
        if (value == null || value.isBlank()) {
            throw new ServiceException(name + "不能为空");
        }
        String text = value.trim();
        if (text.length() > max) {
            throw new ServiceException(name + "长度不能超过" + max);
        }
        return text;
    }
}
