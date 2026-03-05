import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import {
  Card, Typography, Tag, Descriptions, Image, Select, DatePicker, Space,
  Button, Spin, message, Row, Col, List
} from 'antd';
import { ArrowLeftOutlined, EnvironmentOutlined } from '@ant-design/icons';
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, BarChart, Bar } from 'recharts';
import { factoryApi } from '../../api';
import type { FactoryResponse, ProductResponse, ProductionDataPoint } from '../../types';
import { MapContainer, TileLayer, Marker, Popup } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import dayjs from 'dayjs';

const { Title, Text } = Typography;
const { Option } = Select;
const { RangePicker } = DatePicker;
const UPLOADS_BASE_URL = import.meta.env.VITE_UPLOADS_BASE_URL || '/uploads';

const buildProtectedImageUrl = (path: string) => {
  const token = localStorage.getItem('token');
  if (!token) return `${UPLOADS_BASE_URL}/${path}`;
  return `${UPLOADS_BASE_URL}/${path}?access_token=${encodeURIComponent(token)}`;
};

const FactoryDetailPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [factory, setFactory] = useState<FactoryResponse | null>(null);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [selectedProductId, setSelectedProductId] = useState<number | null>(null);
  const [productionData, setProductionData] = useState<ProductionDataPoint[]>([]);
  const [period, setPeriod] = useState('7d');
  const [customRange, setCustomRange] = useState<[dayjs.Dayjs, dayjs.Dayjs] | null>(null);
  const [loading, setLoading] = useState(true);
  const [chartLoading, setChartLoading] = useState(false);

  useEffect(() => {
    if (!id) return;
    const factoryId = parseInt(id);
    Promise.all([
      factoryApi.get(factoryId),
      factoryApi.getProducts(factoryId),
    ]).then(([factoryRes, productsRes]) => {
      setFactory(factoryRes.data);
      setProducts(productsRes.data);
      if (productsRes.data.length > 0) {
        setSelectedProductId(productsRes.data[0].id);
      }
    }).catch(() => message.error('Failed to load factory'))
      .finally(() => setLoading(false));
  }, [id]);

  useEffect(() => {
    if (!id || !selectedProductId) return;
    setChartLoading(true);

    const params: any = {};
    if (customRange) {
      params.from = customRange[0].startOf('day').format('YYYY-MM-DDTHH:mm:ss');
      params.to = customRange[1].endOf('day').format('YYYY-MM-DDTHH:mm:ss');
    } else {
      params.period = period;
    }

    factoryApi.getProductionData(parseInt(id), selectedProductId, params)
      .then(({ data }) => setProductionData(data))
      .catch(() => message.error('Failed to load production data'))
      .finally(() => setChartLoading(false));
  }, [id, selectedProductId, period, customRange]);

  if (loading) return <div style={{ textAlign: 'center', padding: 100 }}><Spin size="large" /></div>;
  if (!factory) return <div>Factory not found</div>;

  const chartData = productionData
    .map((d, index) => {
      const timestamp = new Date(d.timestamp);
      const dateLabel = timestamp.toLocaleDateString();
      const fullLabel = timestamp.toLocaleString();
      return {
        x: `${d.timestamp}__${index}`,
        dateLabel,
        fullLabel,
        quantity: d.quantity,
      };
    })
    .sort((a, b) => {
      const at = new Date(a.x.split('__')[0]).getTime();
      const bt = new Date(b.x.split('__')[0]).getTime();
      return at - bt;
    });

  return (
    <div>
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/factories')} style={{ marginBottom: 16 }}>
        Back to Factories
      </Button>

      <Row gutter={24}>
        <Col span={16}>
          <Card>
            <Title level={3}>
              {factory.name}
              <Tag color={factory.online ? 'green' : 'red'} style={{ marginLeft: 12 }}>
                {factory.online ? '🟢 Online' : '🔴 Offline'}
              </Tag>
            </Title>
            <Descriptions bordered column={2}>
              <Descriptions.Item label="Address">{factory.address}</Descriptions.Item>
              <Descriptions.Item label="Country">{factory.countryName}</Descriptions.Item>
              <Descriptions.Item label="City">{factory.cityName}</Descriptions.Item>
              <Descriptions.Item label="Coordinates">
                <EnvironmentOutlined /> {factory.latitude.toFixed(4)}, {factory.longitude.toFixed(4)}
              </Descriptions.Item>
              <Descriptions.Item label="Last Heartbeat">
                {factory.lastHeartbeat ? new Date(factory.lastHeartbeat).toLocaleString() : 'Never'}
              </Descriptions.Item>
              <Descriptions.Item label="Created">
                {new Date(factory.createdAt).toLocaleDateString()}
              </Descriptions.Item>
            </Descriptions>

            {/* Images */}
            {factory.imagePaths.length > 0 && (
              <div style={{ marginTop: 16 }}>
                <Text strong>Images:</Text>
                <div style={{ display: 'flex', gap: 8, marginTop: 8, flexWrap: 'wrap' }}>
                  {factory.imagePaths.map((path, i) => (
                    <Image key={i} src={buildProtectedImageUrl(path)} width={120} height={90} style={{ objectFit: 'cover', borderRadius: 4 }} />
                  ))}
                </div>
              </div>
            )}
          </Card>
        </Col>
        <Col span={8}>
          <Card title="Location">
            <div style={{ height: 250, borderRadius: 8, overflow: 'hidden' }}>
              <MapContainer center={[factory.latitude, factory.longitude]} zoom={10} style={{ height: '100%', width: '100%' }}>
                <TileLayer url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
                <Marker position={[factory.latitude, factory.longitude]}>
                  <Popup>{factory.name}</Popup>
                </Marker>
              </MapContainer>
            </div>
          </Card>
        </Col>
      </Row>

      {/* Production Review Section */}
      <Card title="📊 Production Review" style={{ marginTop: 24 }}>
        <Row gutter={16} style={{ marginBottom: 16 }}>
          <Col span={8}>
            <Text strong>Product: </Text>
            <Select
              value={selectedProductId}
              onChange={setSelectedProductId}
              style={{ width: '100%' }}
              placeholder="Select a product"
            >
              {products.map(p => <Option key={p.id} value={p.id}>{p.name}</Option>)}
            </Select>
          </Col>
          <Col span={10}>
            <Text strong>Period: </Text>
            <Space>
              {['7d', '30d', '3m', '6m', '1y'].map(p => (
                <Button
                  key={p}
                  type={period === p && !customRange ? 'primary' : 'default'}
                  size="small"
                  onClick={() => { setPeriod(p); setCustomRange(null); }}
                >
                  {p}
                </Button>
              ))}
              <RangePicker
                size="small"
                value={customRange}
                onChange={(dates) => {
                  if (dates && dates[0] && dates[1]) {
                    const diff = dates[1].diff(dates[0], 'day');
                    if (diff > 366) {
                      message.error('Date range cannot exceed 1 year');
                      return;
                    }
                    setCustomRange([dates[0], dates[1]]);
                  } else {
                    setCustomRange(null);
                  }
                }}
              />
            </Space>
          </Col>
        </Row>

        {chartLoading ? (
          <div style={{ textAlign: 'center', padding: 60 }}><Spin /></div>
        ) : chartData.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 60, color: '#999' }}>
            No production data available for this period
          </div>
        ) : (
          <div>
            <Title level={5}>Production Quantity Over Time</Title>
            <ResponsiveContainer width="100%" height={350}>
              <BarChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="x" tickFormatter={(value) => chartData.find(d => d.x === value)?.dateLabel || ''} />
                <YAxis />
                <Tooltip labelFormatter={(_, payload) => payload?.[0]?.payload?.fullLabel || ''} />
                <Bar dataKey="quantity" fill="#1890ff" name="Units Produced" />
              </BarChart>
            </ResponsiveContainer>

            <div style={{ marginTop: 24 }}>
              <ResponsiveContainer width="100%" height={250}>
                <LineChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="x" tickFormatter={(value) => chartData.find(d => d.x === value)?.dateLabel || ''} />
                  <YAxis />
                  <Tooltip labelFormatter={(_, payload) => payload?.[0]?.payload?.fullLabel || ''} />
                  <Line type="monotone" dataKey="quantity" stroke="#52c41a" name="Units Produced" strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>
        )}
      </Card>

      {/* Products List */}
      <Card title={`Products (${products.length})`} style={{ marginTop: 24 }}>
        <List
          dataSource={products}
          renderItem={p => (
            <List.Item>
              <List.Item.Meta
                title={p.name}
                description={`Category: ${p.categoryName || 'N/A'} | Price: €${p.price.toFixed(2)} | Weight: ${p.weight}kg`}
              />
              <Tag color={p.onSale ? 'green' : 'default'}>{p.onSale ? 'On Sale' : 'Not on Sale'}</Tag>
            </List.Item>
          )}
        />
      </Card>
    </div>
  );
};

export default FactoryDetailPage;
