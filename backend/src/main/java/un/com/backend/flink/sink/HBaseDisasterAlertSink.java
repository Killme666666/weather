package un.com.backend.flink.sink;

import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;
import un.com.backend.flink.model.AlertEvent;

/**
 * Flink 写入 HBase disaster:alert 表的 Sink
 * RowKey = alertId
 * CF: info, location, relation
 */
public class HBaseDisasterAlertSink extends RichSinkFunction<AlertEvent> {
    private static final long serialVersionUID = 1L;

    private final String zkQuorum;
    private final String zkPort;
    private Connection connection;
    private Table table;

    public HBaseDisasterAlertSink(String zkQuorum, String zkPort) {
        this.zkQuorum = zkQuorum;
        this.zkPort = zkPort;
    }

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        org.apache.hadoop.conf.Configuration conf = HBaseConfiguration.create();
        conf.set("hbase.zookeeper.quorum", zkQuorum);
        conf.set("hbase.zookeeper.property.clientPort", zkPort);
        this.connection = ConnectionFactory.createConnection(conf);
        this.table = connection.getTable(TableName.valueOf("disaster:alert"));
    }

    @Override
    public void invoke(AlertEvent alert, Context context) throws Exception {
        if (alert == null || alert.getAlertId() == null) return;

        Put put = new Put(Bytes.toBytes(alert.getAlertId()));

        // CF: info
        putColumn(put, "info", "eventId", alert.getEventId());
        putColumn(put, "info", "disasterCategory", alert.getDisasterCategory());
        putColumn(put, "info", "alertType", alert.getAlertType());
        putColumn(put, "info", "severity", alert.getSeverity());
        if (alert.getLevel() != null) putColumn(put, "info", "level", String.valueOf(alert.getLevel()));
        putColumn(put, "info", "title", alert.getTitle());
        putColumn(put, "info", "message", alert.getMessage());
        putColumn(put, "info", "suggestion", alert.getSuggestion());
        putColumn(put, "info", "occurrenceTime", alert.getOccurrenceTime());
        putColumn(put, "info", "alertTime", alert.getAlertTime());
        putColumn(put, "info", "status", alert.getStatus());
        putColumn(put, "info", "updatedTime", alert.getUpdatedTime());
        if (alert.getTsunamiRisk() != null)
            putColumn(put, "info", "tsunamiRisk", String.valueOf(alert.getTsunamiRisk()));

        // CF: location
        if (alert.getLocation() != null) {
            putColumn(put, "location", "name", alert.getLocation().getName());
            if (alert.getLocation().getLongitude() != null)
                putColumn(put, "location", "lng", String.valueOf(alert.getLocation().getLongitude()));
            if (alert.getLocation().getLatitude() != null)
                putColumn(put, "location", "lat", String.valueOf(alert.getLocation().getLatitude()));
            putColumn(put, "location", "city", alert.getLocation().getCity());
            putColumn(put, "location", "province", alert.getLocation().getProvince());
        }

        // CF: relation
        if (alert.getEventId() != null)
            putColumn(put, "relation", "eventId", alert.getEventId());
        if (alert.getPopulationAtRisk() != null)
            putColumn(put, "relation", "populationAtRisk", String.valueOf(alert.getPopulationAtRisk()));

        table.put(put);
    }

    private void putColumn(Put put, String family, String qualifier, String value) {
        if (value != null) {
            put.addColumn(Bytes.toBytes(family), Bytes.toBytes(qualifier), Bytes.toBytes(value));
        }
    }

    @Override
    public void close() throws Exception {
        if (table != null) table.close();
        if (connection != null && !connection.isClosed()) connection.close();
        super.close();
    }
}
