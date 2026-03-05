import React, { useState, useEffect, useCallback } from 'react';
import { Table, Input, Button, Space, Tag, Modal, Form, Upload, message, Card, Avatar, Typography } from 'antd';
import { SearchOutlined, PlusOutlined, UserOutlined, UploadOutlined, StopOutlined, CheckCircleOutlined } from '@ant-design/icons';
import { managerApi } from '../../api';
import type { UserResponse } from '../../types';
import { useAuth } from '../../context/AuthContext';

const { Title } = Typography;
const UPLOADS_BASE_URL = import.meta.env.VITE_UPLOADS_BASE_URL || '/uploads';

const buildProtectedImageUrl = (path: string) => {
  const token = localStorage.getItem('token');
  if (!token) return `${UPLOADS_BASE_URL}/${path}`;
  return `${UPLOADS_BASE_URL}/${path}?access_token=${encodeURIComponent(token)}`;
};

const ManagerListPage: React.FC = () => {
  const [managers, setManagers] = useState<UserResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [modalOpen, setModalOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [profileImage, setProfileImage] = useState<File | null>(null);
  const [form] = Form.useForm();
  const { isSuperManager } = useAuth();

  const fetchManagers = useCallback(async () => {
    setLoading(true);
    try {
      const { data } = await managerApi.list({ search: search || undefined, page, size: 20 });
      setManagers(data.content);
      setTotal(data.totalElements);
    } catch {
      message.error('Failed to load managers');
    } finally {
      setLoading(false);
    }
  }, [search, page]);

  useEffect(() => { fetchManagers(); }, [fetchManagers]);

  const handleCreateManager = async (values: any) => {
    setCreating(true);
    try {
      await managerApi.create(values, profileImage || undefined);
      message.success('Manager created! They will need to change their password on first login.');
      setModalOpen(false);
      form.resetFields();
      setProfileImage(null);
      fetchManagers();
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Failed to create manager');
    } finally {
      setCreating(false);
    }
  };

  const handleBlock = async (id: number) => {
    try {
      await managerApi.block(id);
      message.success('Manager blocked');
      fetchManagers();
    } catch { message.error('Failed to block manager'); }
  };

  const handleUnblock = async (id: number) => {
    try {
      await managerApi.unblock(id);
      message.success('Manager unblocked');
      fetchManagers();
    } catch { message.error('Failed to unblock manager'); }
  };

  const columns = [
    {
      title: 'Profile', dataIndex: 'profileImagePath', width: 60,
      render: (path: string) => (
        <Avatar src={path ? buildProtectedImageUrl(path) : undefined} icon={<UserOutlined />} />
      ),
    },
    { title: 'Username', dataIndex: 'username', sorter: true },
    { title: 'First Name', dataIndex: 'firstName' },
    { title: 'Last Name', dataIndex: 'lastName' },
    { title: 'Email', dataIndex: 'email' },
    {
      title: 'Role', dataIndex: 'role',
      render: (role: string) => (
        <Tag color={role === 'SUPER_MANAGER' ? 'gold' : 'blue'}>{role.replace('_', ' ')}</Tag>
      ),
    },
    {
      title: 'Status', dataIndex: 'blocked',
      render: (blocked: boolean) => (
        <Tag color={blocked ? 'red' : 'green'}>{blocked ? 'Blocked' : 'Active'}</Tag>
      ),
    },
    ...(isSuperManager ? [{
      title: 'Actions', key: 'actions',
      render: (_: any, record: UserResponse) => (
        record.role !== 'SUPER_MANAGER' ? (
          <Space>
            {record.blocked ? (
              <Button size="small" icon={<CheckCircleOutlined />} onClick={() => handleUnblock(record.id)}>Unblock</Button>
            ) : (
              <Button size="small" danger icon={<StopOutlined />} onClick={() => handleBlock(record.id)}>Block</Button>
            )}
          </Space>
        ) : null
      ),
    }] : []),
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 16 }}>
        <Title level={3}>👥 Managers</Title>
        {isSuperManager && (
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setModalOpen(true)}>
            Add Manager
          </Button>
        )}
      </div>

      <Card style={{ marginBottom: 16 }}>
        <Input
          placeholder="Search managers by name, username, or email..."
          prefix={<SearchOutlined />}
          value={search}
          onChange={(e) => { setSearch(e.target.value); setPage(0); }}
          allowClear
          size="large"
        />
      </Card>

      <Table
        dataSource={managers}
        columns={columns}
        rowKey="id"
        loading={loading}
        pagination={{
          current: page + 1,
          total,
          pageSize: 20,
          onChange: (p) => setPage(p - 1),
          showTotal: (t) => `Total ${t} managers`,
        }}
      />

      <Modal
        title="Create New Manager"
        open={modalOpen}
        onCancel={() => { setModalOpen(false); form.resetFields(); }}
        footer={null}
      >
        <Form form={form} layout="vertical" onFinish={handleCreateManager}>
          <Form.Item name="username" label="Username" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="firstName" label="First Name" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="lastName" label="Last Name" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="email" label="Email" rules={[{ required: true, type: 'email' }]}>
            <Input />
          </Form.Item>
          <Form.Item
            name="password"
            label="Password"
            rules={[
              { required: true, message: 'Password is required' },
              { min: 8, message: 'Password must be at least 8 characters' },
            ]}
          >
            <Input.Password />
          </Form.Item>
          <Form.Item
            name="confirmPassword"
            label="Confirm Password"
            dependencies={['password']}
            rules={[
              { required: true, message: 'Please confirm password' },
              ({ getFieldValue }) => ({
                validator(_, value) {
                  if (!value || getFieldValue('password') === value) {
                    return Promise.resolve();
                  }
                  return Promise.reject(new Error('Passwords do not match'));
                },
              }),
            ]}
          >
            <Input.Password />
          </Form.Item>
          <Form.Item label="Profile Image">
            <Upload
              beforeUpload={(file) => { setProfileImage(file); return false; }}
              maxCount={1}
              accept="image/*"
            >
              <Button icon={<UploadOutlined />}>Select Image</Button>
            </Upload>
          </Form.Item>
          <Form.Item>
            <Button type="primary" htmlType="submit" loading={creating} block>
              Create Manager
            </Button>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default ManagerListPage;
