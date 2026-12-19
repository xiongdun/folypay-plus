package com.folypay.mall.integration.foal.service;

import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.client.FoalSignatures;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalSyncCheckpoint;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalSyncCheckpointMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** FOAL 商品、门店、经销商分页增量同步，失败只推进断点页、不推进一致版本。 */
@Service
public class FoalMasterDataSyncService {

    private static final List<String> TYPES = List.of("PRODUCT", "STORE", "DISTRIBUTOR");

    private final FoalClient client;
    private final FoalExternalMappingMapper mappingMapper;
    private final FoalSyncCheckpointMapper checkpointMapper;
    private final FoalIntegrationProperties properties;
    private final Clock clock;

    @Autowired
    public FoalMasterDataSyncService(FoalClient client, FoalExternalMappingMapper mappingMapper,
                                     FoalSyncCheckpointMapper checkpointMapper,
                                     FoalIntegrationProperties properties) {
        this(client, mappingMapper, checkpointMapper, properties, Clock.systemUTC());
    }

    public FoalMasterDataSyncService(FoalClient client, FoalExternalMappingMapper mappingMapper,
                                     FoalSyncCheckpointMapper checkpointMapper,
                                     FoalIntegrationProperties properties, Clock clock) {
        this.client = client;
        this.mappingMapper = mappingMapper;
        this.checkpointMapper = checkpointMapper;
        this.properties = properties;
        this.clock = clock;
    }

    @Lock4j(keys = {"#type + ':' + #from + ':' + #to"}, acquireTimeout = 0)
    public FoalModels.SyncSnapshot synchronize(String type, Instant from, Instant to) {
        if (!TYPES.contains(type) || from == null || to == null || !from.isBefore(to)) {
            throw new ServiceException("FOAL 同步类型或时间范围无效");
        }
        String syncVersion = version(type, from, to);
        FoalSyncCheckpoint checkpoint = checkpoint(type);
        if (checkpoint != null && "SUCCESS".equals(checkpoint.getStatus())
            && syncVersion.equals(checkpoint.getSyncVersion())) {
            return snapshot(checkpoint);
        }
        if (checkpoint == null) {
            checkpoint = new FoalSyncCheckpoint();
            checkpoint.setSyncType(type);
            checkpoint.setConsistentVersion(null);
            checkpoint.setNextPage(1);
            checkpoint.setLastSuccessTime(null);
            checkpoint.setItemCount(0L);
        } else if (!syncVersion.equals(checkpoint.getSyncVersion())) {
            checkpoint.setNextPage(1);
            checkpoint.setItemCount(0L);
        }
        checkpoint.setSyncVersion(syncVersion);
        checkpoint.setWindowStart(LocalDateTime.ofInstant(from, ZoneOffset.UTC));
        checkpoint.setWindowEnd(LocalDateTime.ofInstant(to, ZoneOffset.UTC));
        checkpoint.setStatus("IN_PROGRESS");
        checkpoint.setCheckpointTime(LocalDateTime.now(clock));
        checkpoint.setLastError(null);
        save(checkpoint);

        int page = checkpoint.getNextPage() == null ? 1 : checkpoint.getNextPage();
        long itemCount = checkpoint.getItemCount() == null ? 0 : checkpoint.getItemCount();
        try {
            for (int count = 0; count < properties.getSync().getMaxPages(); count++, page++) {
                FoalModels.Page<FoalModels.MasterData> result = client.masterData(type, page,
                    properties.getSync().getPageSize(), from, to);
                for (FoalModels.MasterData item : result.items()) {
                    upsert(type, item, syncVersion);
                }
                itemCount += result.items().size();
                checkpoint.setNextPage(page + 1);
                checkpoint.setItemCount(itemCount);
                checkpoint.setCheckpointTime(LocalDateTime.now(clock));
                save(checkpoint);
                if (result.items().isEmpty() || page >= result.totalPages()) {
                    checkpoint.setStatus("SUCCESS");
                    checkpoint.setConsistentVersion(syncVersion);
                    checkpoint.setNextPage(1);
                    checkpoint.setLastSuccessTime(LocalDateTime.now(clock));
                    checkpoint.setItemCount(result.total());
                    checkpoint.setCheckpointTime(LocalDateTime.now(clock));
                    save(checkpoint);
                    return snapshot(checkpoint);
                }
            }
            throw new ServiceException("FOAL 同步超过最大分页预算");
        } catch (RuntimeException exception) {
            checkpoint.setStatus("FAILED");
            checkpoint.setNextPage(page);
            checkpoint.setItemCount(itemCount);
            checkpoint.setLastError(errorCategory(exception));
            checkpoint.setCheckpointTime(LocalDateTime.now(clock));
            save(checkpoint);
            throw exception;
        }
    }

    /** 缓存只代表最后成功时点，绝不伪装为实时 FOAL 结果。 */
    public FoalModels.SyncSnapshot cachedSnapshot(String type) {
        FoalSyncCheckpoint checkpoint = checkpoint(type);
        if (checkpoint == null || checkpoint.getLastSuccessTime() == null) {
            throw new ServiceException("FOAL 尚无成功同步快照");
        }
        return snapshot(checkpoint);
    }

    private void upsert(String type, FoalModels.MasterData item, String syncVersion) {
        FoalExternalMapping mapping = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, type)
            .eq(FoalExternalMapping::getExternalId, item.externalId())
            .last("limit 1"));
        String hash = FoalSignatures.sha256(item.payload());
        if (mapping == null) {
            mapping = new FoalExternalMapping();
            mapping.setMappingType(type);
            mapping.setExternalId(item.externalId());
            mapping.setOwnerSystem("NEW");
        } else if (hash.equals(mapping.getPayloadHash()) && syncVersion.equals(mapping.getSyncVersion())) {
            return;
        }
        mapping.setPayloadData(item.payload());
        mapping.setPayloadHash(hash);
        mapping.setExternalUpdatedTime(item.externalUpdatedAt());
        mapping.setSyncVersion(syncVersion);
        if (mapping.getMappingId() == null) {
            mappingMapper.insert(mapping);
        } else {
            mappingMapper.updateById(mapping);
        }
    }

    private FoalSyncCheckpoint checkpoint(String type) {
        return checkpointMapper.selectOne(Wrappers.<FoalSyncCheckpoint>lambdaQuery()
            .eq(FoalSyncCheckpoint::getSyncType, type).last("limit 1"));
    }

    private void save(FoalSyncCheckpoint checkpoint) {
        if (checkpoint.getCheckpointId() == null) {
            checkpointMapper.insert(checkpoint);
        } else {
            checkpointMapper.updateById(checkpoint);
        }
    }

    private static FoalModels.SyncSnapshot snapshot(FoalSyncCheckpoint checkpoint) {
        return new FoalModels.SyncSnapshot(checkpoint.getSyncType(), checkpoint.getConsistentVersion(),
            checkpoint.getLastSuccessTime(), false, checkpoint.getItemCount() == null ? 0 : checkpoint.getItemCount());
    }

    private static String version(String type, Instant from, Instant to) {
        return FoalSignatures.sha256(type + "|" + from + "|" + to).substring(0, 32);
    }

    private static String errorCategory(RuntimeException exception) {
        if (exception instanceof com.folypay.mall.integration.foal.client.FoalClientException clientException) {
            return clientException.getCategory().name();
        }
        return exception.getClass().getSimpleName();
    }
}
