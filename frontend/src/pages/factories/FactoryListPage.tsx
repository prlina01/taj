import React, { useState, useEffect, useCallback } from 'react';
import {
  Table, Input, Button, Space, Tag, Modal, Form, Upload, Select,
  message, Card, Typography, Row, Col
} from 'antd';
import {
  SearchOutlined, PlusOutlined, EditOutlined, DeleteOutlined,
  UploadOutlined, EnvironmentOutlined
} from '@ant-design/icons';
import { factoryApi, locationApi } from '../../api';
import type { FactoryResponse, Country, City } from '../../types';
import { MapContainer, TileLayer, Marker, useMapEvents } from 'react-leaflet';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';

// Fix leaflet default marker icon
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png';
import markerIcon from 'leaflet/dist/images/marker-icon.png';
import markerShadow from 'leaflet/dist/images/marker-shadow.png';

delete (L.Icon.Default.prototype as any)._getIconUrl;
L.Icon.Default.mergeOptions({
  iconRetinaUrl: markerIcon2x,
  iconUrl: markerIcon,
  shadowUrl: markerShadow,
});

const { Title } = Typography;
const { Option } = Select;

// Map click handler component
const MapClickHandler: React.FC<{ onLocationSelect: (lat: number, lng: number) => void }> = ({ onLocationSelect }) => {
  useMapEvents({
    click(e) {
      onLocationSelect(e.latlng.lat, e.latlng.lng);
    },
  });
  return null;
};

const FactoryListPage: React.FC = () => {
  const [factories, setFactories] = useState<FactoryResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingFactory, setEditingFactory] = useState<FactoryResponse | null>(null);
  const [saving, setSaving] = useState(false);
  const [images, setImages] = useState<File[]>([]);
  const [countries, setCountries] = useState<Country[]>([]);
  const [cities, setCities] = useState<City[]>([]);
  const [mapPosition, setMapPosition] = useState<[number, number]>([44.8, 20.5]); // Belgrade default
  const [form] = Form.useForm();

  const fetchFactories = useCallback(async () => {
    setLoading(true);
    try {
      const { data } = await factoryApi.search({ search: search || undefined, page, size: 20 });
      setFactories(data.content);
      setTotal(data.totalElements);
    } catch {
      message.error('Failed to load factories');
    } finally {
      setLoading(false);
    }
  }, [search, page]);

  useEffect(() => { fetchFactories(); }, [fetchFactories]);

  useEffect(() => {
    locationApi.getCountries().then(r => setCountries(r.data));
  }, []);

  const handleCountryChange = async (countryId: number) => {
    form.setFieldValue('cityId', undefined);
    try {
      const { data } = await locationApi.getCities(countryId);
      setCities(data);
    } catch {}
  };

  const handleLocationSelect = (lat: number, lng: number) => {
    setMapPosition([lat, lng]);
    form.setFieldsValue({ latitude: lat, longitude: lng });
  };

  const handleSave = async (values: any) => {
    setSaving(true);
    try {
      if (editingFactory) {
        await factoryApi.update(editingFactory.id, values, images.length > 0 ? images : undefined);
        message.success('Factory updated');
      } else {
        await factoryApi.create(values, images.length > 0 ? images : undefined);
        message.success('Factory created');
      }
      setModalOpen(false);
      setEditingFactory(null);
      form.resetFields();
      setImages([]);
      fetchFactories();
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Failed to save factory');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = (id: number) => {
    Modal.confirm({
      title: 'Delete Factory',
      content: 'Are you sure? This will permanently delete this factory.',
      onOk: async () => {
        try {
          await factoryApi.delete(id);
          message.success('Factory deleted');
          fetchFactories();
        } catch { message.error('Failed to delete'); }
      },
    });
  };

  const openEdit = async (factory: FactoryResponse) => {
    setEditingFactory(factory);
    if (factory.countryId) {
      const { data } = await locationApi.getCities(factory.countryId);
      setCities(data);
    }
    setMapPosition([factory.latitude, factory.longitude]);
    form.setFieldsValue({
      name: factory.name,
      address: factory.address,
      countryId: factory.countryId,
      cityId: factory.cityId,
      latitude: factory.latitude,
      longitude: factory.longitude,
    });
    setModalOpen(true);
  };

  const columns = [
    { title: 'Name', dataIndex: 'name', sorter: true },
    { title: 'Address', dataIndex: 'address' },
    { title: 'Country', dataIndex: 'countryName' },
    { title: 'City', dataIndex: 'cityName' },
    {
      title: 'Status', dataIndex: 'online',
      render: (online: boolean) => (
        <Tag color={online ? 'green' : 'red'}>
          {online ? '🟢 Online' : '🔴 Offline'}
        </Tag>
      ),
    },
    {
      title: 'Location', key: 'location',
      render: (_: any, r: FactoryResponse) => (
        <span><EnvironmentOutlined /> {r.latitude.toFixed(2)}, {r.longitude.toFixed(2)}</span>
      ),
    },
    {
      title: 'Actions', key: 'actions',
      render: (_: any, record: FactoryResponse) => (
        <Space>
          <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(record)}>Edit</Button>
          <Button size="small" danger icon={<DeleteOutlined />} onClick={() => handleDelete(record.id)}>Delete</Button>
          <Button size="small" type="link" onClick={() => window.location.href = `/factories/${record.id}`}>
            View Details
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 16 }}>
        <Title level={3}>🏭 Factories</Title>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => {
          setEditingFactory(null);
          form.resetFields();
          setCities([]);
          setMapPosition([44.8, 20.5]);
          setModalOpen(true);
        }}>
          Add Factory
        </Button>
      </div>

      <Card style={{ marginBottom: 16 }}>
        <Input
          placeholder="Search factories by name, address, country, or city..."
          prefix={<SearchOutlined />}
          value={search}
          onChange={(e) => { setSearch(e.target.value); setPage(0); }}
          allowClear
          size="large"
        />
      </Card>

      <Table
        dataSource={factories}
        columns={columns}
        rowKey="id"
        loading={loading}
        pagination={{
          current: page + 1, total, pageSize: 20,
          onChange: (p) => setPage(p - 1),
          showTotal: (t) => `Total ${t} factories`,
        }}
      />

      <Modal
        title={editingFactory ? 'Edit Factory' : 'Create Factory'}
        open={modalOpen}
        onCancel={() => { setModalOpen(false); setEditingFactory(null); form.resetFields(); setCities([]); }}
        footer={null}
        width={700}
      >
        <Form form={form} layout="vertical" onFinish={handleSave}>
          <Form.Item name="name" label="Factory Name" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="address" label="Address">
            <Input />
          </Form.Item>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="countryId" label="Country" rules={[{ required: true }]}>
                <Select placeholder="Select country" showSearch
                  filterOption={(input, option) =>
                    (option?.children as unknown as string)?.toLowerCase().includes(input.toLowerCase())
                  }
                  onChange={handleCountryChange}
                >
                  {countries.map(c => <Option key={c.id} value={c.id}>{c.name}</Option>)}
                </Select>
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="cityId" label="City" rules={[{ required: true }]}> 
                <Select
                  placeholder={form.getFieldValue('countryId') ? 'Select city' : 'Select country first'}
                  showSearch
                  disabled={!form.getFieldValue('countryId')}
                  filterOption={(input, option) =>
                    (option?.children as unknown as string)?.toLowerCase().includes(input.toLowerCase())
                  }
                >
                  {cities.map(c => <Option key={c.id} value={c.id}>{c.name}</Option>)}
                </Select>
              </Form.Item>
            </Col>
          </Row>

          {/* Map for location selection */}
          <Form.Item label="Location (click on map to select)">
            <div style={{ height: 300, borderRadius: 8, overflow: 'hidden' }}>
              <MapContainer
                center={mapPosition}
                zoom={6}
                style={{ height: '100%', width: '100%' }}
                key={`${mapPosition[0]}-${mapPosition[1]}`}
              >
                <TileLayer
                  attribution='&copy; <a href="https://osm.org/copyright">OpenStreetMap</a>'
                  url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                />
                <Marker position={mapPosition} />
                <MapClickHandler onLocationSelect={handleLocationSelect} />
              </MapContainer>
            </div>
          </Form.Item>

          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="latitude" label="Latitude" rules={[{ required: true }]}>
                <Input type="number" step="0.000001" readOnly />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="longitude" label="Longitude" rules={[{ required: true }]}>
                <Input type="number" step="0.000001" readOnly />
              </Form.Item>
            </Col>
          </Row>

          <Form.Item label="Factory Images">
            <Upload
              beforeUpload={(file) => { setImages(prev => [...prev, file]); return false; }}
              multiple
              accept="image/*"
              onRemove={(file) => {
                setImages(prev => prev.filter(f => f.name !== file.name));
              }}
            >
              <Button icon={<UploadOutlined />}>Upload Images</Button>
            </Upload>
          </Form.Item>

          <Form.Item>
            <Button type="primary" htmlType="submit" loading={saving} block>
              {editingFactory ? 'Update Factory' : 'Create Factory'}
            </Button>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default FactoryListPage;
