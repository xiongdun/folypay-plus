package org.apache.dubbo.metadata.store.redis;

import org.apache.dubbo.common.URL;
import org.apache.dubbo.metadata.report.MetadataReport;
import org.apache.dubbo.metadata.report.support.AbstractMetadataReportFactory;

/**
 * RedisMetadataReportFactory.
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class RedissonMetadataReportFactory extends AbstractMetadataReportFactory {

    /**
     * create metadata report
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public MetadataReport createMetadataReport(URL url) {
        return new RedissonMetadataReport(url);
    }

}
