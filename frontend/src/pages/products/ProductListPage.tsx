import React, { useState, useEffect, useCallback } from 'react';
import {
  Table, Input, Button, Space, Tag, Modal, Form, Upload, Select,
  InputNumber, Switch, message, Card, Typography, Row, Col, Image, Slider
} from 'antd';
import {
  SearchOutlined, PlusOutlined, EditOutlined, DeleteOutlined,
  UploadOutlined
} from '@ant-design/icons';
import { productApi, factoryApi } from '../../api';
import type { ProductResponse, CategoryResponse, FactoryResponse } from '../../types';

const { Title, Text } = Typography;
const { Option } = Select;
const UPLOADS_BASE_URL = import.meta.env.VITE_UPLOADS_BASE_URL || '/uploads';

const buildProtectedImageUrl = (path: string) => {
  const token = localStorage.getItem('token');
  if (!token) return `${UPLOADS_BASE_URL}/${path}`;
  return `${UPLOADS_BASE_URL}/${path}?access_token=${encodeURIComponent(token)}`;
};

const ProductListPage: React.FC = () => {
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [factories, setFactories] = useState<FactoryResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<number | undefined>();
  const [onSaleFilter, setOnSaleFilter] = useState<boolean | undefined>();
  const [priceRange, setPriceRange] = useState<[number, number]>([0, 10000]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<ProductResponse | null>(null);
  const [saving, setSaving] = useState(false);
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [form] = Form.useForm();

  // Category modal
  const [catModalOpen, setCatModalOpen] = useState(false);
  const [catForm] = Form.useForm();

  const fetchProducts = useCallback(async () => {
    setLoading(true);
    try {
      const { data } = await productApi.search({
        search: search || undefined,
        categoryId: categoryFilter,
        onSale: onSaleFilter,
        minPrice: priceRange[0] > 0 ? priceRange[0] : undefined,
        maxPrice: priceRange[1] < 10000 ? priceRange[1] : undefined,
        page,
        size: 20,
      });
      setProducts(data.content);
      setTotal(data.totalElements);
    } catch {
      message.error('Failed to load products');
    } finally {
      setLoading(false);
    }
  }, [search, categoryFilter, onSaleFilter, priceRange, page]);

  const fetchCategories = async () => {
    try {
      const { data } = await productApi.getCategories();
      setCategories(data);
    } catch {}
  };

  const fetchFactories = async () => {
    try {
      const { data } = await factoryApi.search({ size: 1000 });
      setFactories(data.content);
    } catch {}
  };

  useEffect(() => { fetchProducts(); }, [fetchProducts]);
  useEffect(() => { fetchCategories(); fetchFactories(); }, []);

  const handleSave = async (values: any) => {
    setSaving(true);
    try {
      const payload = {
        ...values,
        factoryIds: values.factoryIds || [],
      };
      if (editingProduct) {
        await productApi.update(editingProduct.id, payload, imageFile || undefined);
        message.success('Product updated');
      } else {
        await productApi.create(payload, imageFile || undefined);
        message.success('Product created');
      }
      setModalOpen(false);
      setEditingProduct(null);
      form.resetFields();
      setImageFile(null);
      fetchProducts();
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Failed to save product');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id: number) => {
    Modal.confirm({
      title: 'Delete Product',
      content: 'Are you sure you want to delete this product?',
      onOk: async () => {
        try {
          await productApi.delete(id);
          message.success('Product deleted');
          fetchProducts();
        } catch { message.error('Failed to delete'); }
      },
    });
  };

  const handleToggleSale = async (id: number) => {
    try {
      await productApi.toggleSale(id);
      fetchProducts();
    } catch { message.error('Failed to toggle sale status'); }
  };

  const openEdit = (product: ProductResponse) => {
    setEditingProduct(product);
    form.setFieldsValue({
      name: product.name,
      description: product.description,
      price: product.price,
      weight: product.weight,
      categoryId: product.categoryId,
      onSale: product.onSale,
      factoryIds: product.factories.map(f => f.id),
    });
    setModalOpen(true);
  };

  const handleCreateCategory = async (values: { name: string; description: string }) => {
    try {
      await productApi.createCategory(values.name, values.description);
      message.success('Category created');
      setCatModalOpen(false);
      catForm.resetFields();
      fetchCategories();
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Failed to create category');
    }
  };

  const columns = [
    {
      title: 'Image', dataIndex: 'imagePath', width: 80,
      render: (path: string) => path ? (
        <Image src={buildProtectedImageUrl(path)} width={50} height={50} style={{ objectFit: 'cover', borderRadius: 4 }} />
      ) : <div style={{ width: 50, height: 50, background: '#f0f0f0', borderRadius: 4, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>🍫</div>,
    },
    { title: 'Name', dataIndex: 'name', sorter: true },
    {
      title: 'Category', dataIndex: 'categoryName',
      render: (name: string) => name ? <Tag color="blue">{name}</Tag> : <Tag>Uncategorized</Tag>,
    },
    {
      title: 'Price', dataIndex: 'price',
      render: (price: number) => `€${price.toFixed(2)}`,
      sorter: true,
    },
    {
      title: 'Weight', dataIndex: 'weight',
      render: (w: number) => `${w} kg`,
    },
    {
      title: 'On Sale', dataIndex: 'onSale',
      render: (onSale: boolean, record: ProductResponse) => (
        <Switch checked={onSale} onChange={() => handleToggleSale(record.id)} size="small" />
      ),
    },
    {
      title: 'Factories', dataIndex: 'factories',
      render: (factories: { id: number; name: string }[]) => (
        <span>{factories.length} {factories.length === 1 ? 'factory' : 'factories'}</span>
      ),
    },
    {
      title: 'Actions', key: 'actions',
      render: (_: any, record: ProductResponse) => (
        <Space>
          <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(record)}>Edit</Button>
          <Button size="small" danger icon={<DeleteOutlined />} onClick={() => handleDelete(record.id)}>Delete</Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 16 }}>
        <Title level={3}>📦 Products</Title>
        <Space>
          <Button onClick={() => setCatModalOpen(true)}>Add Categories</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => { setEditingProduct(null); form.resetFields(); setModalOpen(true); }}>
            Add Product
          </Button>
        </Space>
      </div>

      {/* Search & Filters */}
      <Card style={{ marginBottom: 16 }}>
        <Row gutter={16}>
          <Col span={8}>
            <Input
              placeholder="Search products..."
              prefix={<SearchOutlined />}
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(0); }}
              allowClear
            />
          </Col>
          <Col span={5}>
            <Select
              placeholder="Category"
              value={categoryFilter}
              onChange={(v) => { setCategoryFilter(v); setPage(0); }}
              allowClear
              style={{ width: '100%' }}
            >
              {categories.map(c => <Option key={c.id} value={c.id}>{c.name}</Option>)}
            </Select>
          </Col>
          <Col span={4}>
            <Select
              placeholder="Sale status"
              value={onSaleFilter}
              onChange={(v) => { setOnSaleFilter(v); setPage(0); }}
              allowClear
              style={{ width: '100%' }}
            >
              <Option value={true}>On Sale</Option>
              <Option value={false}>Not on Sale</Option>
            </Select>
          </Col>
          <Col span={7}>
            <Text type="secondary">Price: €{priceRange[0]} - €{priceRange[1]}</Text>
            <Slider range min={0} max={10000} value={priceRange} onChange={(v) => setPriceRange(v as [number, number])} onChangeComplete={() => { setPage(0); fetchProducts(); }} />
          </Col>
        </Row>
      </Card>

      <Table
        dataSource={products}
        columns={columns}
        rowKey="id"
        loading={loading}
        pagination={{
          current: page + 1, total, pageSize: 20,
          onChange: (p) => setPage(p - 1),
          showTotal: (t) => `Total ${t} products`,
        }}
      />

      {/* Product Modal */}
      <Modal
        title={editingProduct ? 'Edit Product' : 'Create Product'}
        open={modalOpen}
        onCancel={() => { setModalOpen(false); setEditingProduct(null); form.resetFields(); }}
        footer={null}
        width={600}
      >
        <Form form={form} layout="vertical" onFinish={handleSave}>
          <Form.Item name="name" label="Name" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="description" label="Description">
            <Input.TextArea rows={3} />
          </Form.Item>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="price" label="Price (€)" rules={[{ required: true }]}>
                <InputNumber min={0.01} step={0.01} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="weight" label="Weight (kg)" rules={[{ required: true }]}>
                <InputNumber min={0.001} step={0.1} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="categoryId" label="Category">
            <Select placeholder="Select category" allowClear>
              {categories.map(c => <Option key={c.id} value={c.id}>{c.name}</Option>)}
            </Select>
          </Form.Item>
          <Form.Item name="factoryIds" label="Produced in Factories">
            <Select mode="multiple" placeholder="Select factories" allowClear showSearch
              filterOption={(input, option) =>
                (option?.children as unknown as string)?.toLowerCase().includes(input.toLowerCase())
              }
            >
              {factories.map(f => <Option key={f.id} value={f.id}>{f.name}</Option>)}
            </Select>
          </Form.Item>
          <Form.Item name="onSale" label="On Sale" valuePropName="checked">
            <Switch />
          </Form.Item>
          <Form.Item label="Product Image">
            <Upload beforeUpload={(file) => { setImageFile(file); return false; }} maxCount={1} accept="image/*">
              <Button icon={<UploadOutlined />}>Select Image</Button>
            </Upload>
          </Form.Item>
          <Form.Item>
            <Button type="primary" htmlType="submit" loading={saving} block>
              {editingProduct ? 'Update Product' : 'Create Product'}
            </Button>
          </Form.Item>
        </Form>
      </Modal>

      {/* Category Modal */}
      <Modal
        title="Add Categories"
        open={catModalOpen}
        onCancel={() => setCatModalOpen(false)}
        footer={null}
      >
        <div style={{ marginBottom: 16 }}>
          {categories.map(c => (
            <Tag key={c.id}>
              {c.name}
            </Tag>
          ))}
        </div>
        <Form form={catForm} layout="inline" onFinish={handleCreateCategory}>
          <Form.Item name="name" rules={[{ required: true }]}>
            <Input placeholder="Category name" />
          </Form.Item>
          <Form.Item name="description">
            <Input placeholder="Description" />
          </Form.Item>
          <Form.Item style={{ marginTop: 8 }}>
            <Button type="primary" htmlType="submit">Add</Button>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default ProductListPage;
