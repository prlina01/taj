import React, { useEffect, useState } from 'react';
import { Card, Typography, Row, Col, Statistic } from 'antd';
import { ShopOutlined, TeamOutlined, AppstoreOutlined, ExperimentOutlined } from '@ant-design/icons';
import { useAuth } from '../context/AuthContext';
import { factoryApi, managerApi, productApi } from '../api';

const { Title, Text } = Typography;

type DashboardStats = {
  products: number;
  factories: number;
  managers: number;
  categories: number;
};

const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const [stats, setStats] = useState<DashboardStats>({
    products: 0,
    factories: 0,
    managers: 0,
    categories: 0,
  });

  useEffect(() => {
    const loadStats = async () => {
      try {
        const [productsRes, factoriesRes, managersRes, categoriesRes] = await Promise.all([
          productApi.search({ page: 0, size: 1 }),
          factoryApi.search({ page: 0, size: 1 }),
          managerApi.list({ page: 0, size: 1 }),
          productApi.getCategories(),
        ]);

        setStats({
          products: productsRes.data.totalElements ?? 0,
          factories: factoriesRes.data.totalElements ?? 0,
          managers: managersRes.data.totalElements ?? 0,
          categories: categoriesRes.data.length ?? 0,
        });
      } catch {
        setStats({
          products: 0,
          factories: 0,
          managers: 0,
          categories: 0,
        });
      }
    };

    loadStats();
  }, []);

  return (
    <div>
      <Title level={2}>Welcome back, {user?.firstName}! 👋</Title>
      <Text type="secondary" style={{ fontSize: 16 }}>
        🍫 Food & Beverage Wholesale Cloud Platform — Manager Dashboard
      </Text>

      <Row gutter={24} style={{ marginTop: 32 }}>
        <Col span={6}>
          <Card hoverable>
            <Statistic title="Products" prefix={<AppstoreOutlined />} value={stats.products} />
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
            <Statistic title="Factories" prefix={<ExperimentOutlined />} value={stats.factories} />
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
            <Statistic title="Managers" prefix={<TeamOutlined />} value={stats.managers} />
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
            <Statistic title="Categories" prefix={<ShopOutlined />} value={stats.categories} />
          </Card>
        </Col>
      </Row>

      <Card style={{ marginTop: 24 }}>
        <Title level={4}>Quick Links</Title>
        <ul>
          <li>Manage your <a href="/products">Products</a> — create, edit, and organize what you sell</li>
          <li>Monitor your <a href="/factories">Factories</a> — track production and online status</li>
          <li>Manage <a href="/managers">Managers</a> — add and manage team members</li>
        </ul>
      </Card>
    </div>
  );
};

export default DashboardPage;
