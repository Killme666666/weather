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
import un.com.backend.flink.model.DisasterEvent;

/**
 * Flink 写入 HBase disaster:event 表的 Sink
 * RowKey = eventId
 * CF: info, location, metrics, prediction
 */
public class HBaseEventSink extends RichSinkFunction<DisasterEvent> {
    private static final long serialVersionUID = 1L;

    private final String zkQuorum;
    private final String zkPort;
    private Connection connection;
    private Table table;

    public HBaseEventSink(String zkQuorum, String zkPort) {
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
        this.table = connection.getTable(TableName.valueOf("disaster:event"));
    }

    @Override
    public void invoke(DisasterEvent event, Context context) throws Exception {
        if (event == null || event.getEventId() == null) return;

        Put put = new Put(Bytes.toBytes(event.getEventId()));

        // CF: info
        putColumn(put, "info", "source", event.getSource());
        putColumn(put, "info", "disasterCategory", event.getDisasterCategory());
        putColumn(put, "info", "disasterName", event.getDisasterName());
        putColumn(put, "info", "severity", event.getSeverity());
        if (event.getLevel() != null) putColumn(put, "info", "level", String.valueOf(event.getLevel()));
        putColumn(put, "info", "occurrenceTime", event.getOccurrenceTime());
        if (event.getValidTime() != null) {
            putColumn(put, "info", "validStart", event.getValidTime().getStart());
            putColumn(put, "info", "validEnd", event.getValidTime().getEnd());
        }

        // CF: location
        if (event.getLocation() != null) {
            putColumn(put, "location", "name", event.getLocation().getName());
            if (event.getLocation().getLongitude() != null)
                putColumn(put, "location", "lng", String.valueOf(event.getLocation().getLongitude()));
            if (event.getLocation().getLatitude() != null)
                putColumn(put, "location", "lat", String.valueOf(event.getLocation().getLatitude()));
            putColumn(put, "location", "country", event.getLocation().getCountry());
            putColumn(put, "location", "province", event.getLocation().getProvince());
            putColumn(put, "location", "city", event.getLocation().getCity());
            putColumn(put, "location", "district", event.getLocation().getDistrict());
        }

        // CF: metrics
        if (event.getMetrics() != null) {
            if (event.getMetrics().getMagnitude() != null)
                putColumn(put, "metrics", "magnitude", String.valueOf(event.getMetrics().getMagnitude()));
            if (event.getMetrics().getDepth() != null)
                putColumn(put, "metrics", "depth", String.valueOf(event.getMetrics().getDepth()));
            if (event.getMetrics().getWindSpeed() != null)
                putColumn(put, "metrics", "windSpeed", String.valueOf(event.getMetrics().getWindSpeed()));
            if (event.getMetrics().getRainfall() != null)
                putColumn(put, "metrics", "rainfall", String.valueOf(event.getMetrics().getRainfall()));
            if (event.getMetrics().getTemperature() != null)
                putColumn(put, "metrics", "temperature", String.valueOf(event.getMetrics().getTemperature()));
            if (event.getMetrics().getVisibility() != null)
                putColumn(put, "metrics", "visibility", String.valueOf(event.getMetrics().getVisibility()));
            if (event.getMetrics().getAqi() != null)
                putColumn(put, "metrics", "aqi", String.valueOf(event.getMetrics().getAqi()));
        }

        // CF: prediction
        if (event.getPrediction() != null) {
            putColumn(put, "prediction", "affectedArea", event.getPrediction().getAffectedArea());
            if (event.getPrediction().getPopulationAtRisk() != null)
                putColumn(put, "prediction", "populationAtRisk", String.valueOf(event.getPrediction().getPopulationAtRisk()));
            if (event.getPrediction().getConfidenceLevel() != null)
                putColumn(put, "prediction", "confidenceLevel", String.valueOf(event.getPrediction().getConfidenceLevel()));
        }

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
