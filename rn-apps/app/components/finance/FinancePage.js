/**
 * 财账页
 * 对接 java-custom 财产管理现有接口（/api/property）：
 *  - 资金：资金账户、新建账户（POST /api/property/funds）、资金流水
 *  - 资产：资产树、资产操作流水、新建资产（POST /api/property/assets）
 *  - 记账（资金增加/扣减，POST /api/property/funds/{id}/transactions）：右下角浮动按钮
 * 页面展示所有资金与资产的账目，不做本地假数据。
 */
import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {
    ActivityIndicator,
    Modal,
    RefreshControl,
    ScrollView,
    StyleSheet,
    Text,
    TextInput,
    TouchableOpacity,
    View,
} from 'react-native';
import {propertyApi} from '../../api';

const FUND_ACTIONS = {
    INCREASE: {label: '增加', color: '#059669', bg: '#ecfdf5', icon: '↑'},
    DECREASE: {label: '扣减', color: '#dc2626', bg: '#fef2f2', icon: '↓'},
    CREATE: {label: '创建', color: '#4f6ef7', bg: '#eef2ff', icon: '•'},
    UPDATE: {label: '更新', color: '#64748b', bg: '#f1f5f9', icon: '•'},
    ARCHIVE: {label: '归档', color: '#64748b', bg: '#f1f5f9', icon: '•'},
};

const ASSET_ACTIONS = {
    PURCHASE: '购入登记',
    CREATE: '登记',
    UPDATE: '更新',
    CONSUME: '消耗',
    ARCHIVE: '归档',
};

const ASSET_STATUS = {
    ACTIVE: '正常',
    CONSUMED: '已消耗',
    ARCHIVED: '已归档',
};

const FUND_STATUS = {
    ACTIVE: '正常',
    ARCHIVED: '已归档',
};

const formatMoney = value => {
    const num = Number(value) || 0;
    return num.toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
};

const formatDateTime = value => {
    if (!value) {
        return '—';
    }
    return String(value).replace('T', ' ').slice(0, 16);
};

const flattenAssets = (nodes, depth = 0, acc = []) => {
    (Array.isArray(nodes) ? nodes : []).forEach(node => {
        acc.push({...node, depth});
        if (Array.isArray(node.children) && node.children.length) {
            flattenAssets(node.children, depth + 1, acc);
        }
    });
    return acc;
};

const recordsOf = page => (Array.isArray(page?.records) ? page.records : []);

const createFundForm = () => ({
    fundId: null,
    direction: 'INCREASE',
    amount: '',
    categoryId: null,
    remark: '',
});

const createFundAccountForm = () => ({
    name: '',
    accountName: '',
    accountNumber: '',
    remark: '',
});

export default function FinancePage() {
    const [tab, setTab] = useState('fund');
    const [fundsExpanded, setFundsExpanded] = useState(false);
    const [fundLogsExpanded, setFundLogsExpanded] = useState(true);
    const [funds, setFunds] = useState([]);
    const [fundLogs, setFundLogs] = useState([]);
    const [categories, setCategories] = useState([]);
    const [assets, setAssets] = useState([]);
    const [assetLogs, setAssetLogs] = useState([]);
    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');

    // modalMode: 'createFund' | 'createAsset' | 'transactFund' | null
    const [modalMode, setModalMode] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const [formError, setFormError] = useState('');
    const [fundForm, setFundForm] = useState(createFundForm());
    const [fundAccountForm, setFundAccountForm] = useState(createFundAccountForm());
    const [assetForm, setAssetForm] = useState({
        name: '',
        category: '',
        estimatedValue: '',
        purchasePrice: '',
        remark: '',
    });

    const fetchAll = useCallback(async (isRefresh = false) => {
        if (isRefresh) {
            setRefreshing(true);
        } else {
            setLoading(true);
        }
        setError('');

        const params = {current: 1, size: 100};
        const results = await Promise.allSettled([
            propertyApi.fundPage(params),
            propertyApi.fundLogs(params),
            propertyApi.categoryOptions(),
            propertyApi.assetTree(),
            propertyApi.assetLogs(params),
        ]);
        const labels = ['资金账户', '资金流水', '资金分类', '资产列表', '资产流水'];
        const failed = [];
        results.forEach((result, index) => {
            if (result.status === 'rejected') {
                failed.push(labels[index]);
            }
        });

        const [fundPageRes, fundLogsRes, categoriesRes, assetTreeRes, assetLogsRes] = results;
        setFunds(
            recordsOf(fundPageRes.status === 'fulfilled' ? fundPageRes.value : null),
        );
        setFundLogs(
            recordsOf(fundLogsRes.status === 'fulfilled' ? fundLogsRes.value : null),
        );
        setCategories(
            categoriesRes.status === 'fulfilled' && Array.isArray(categoriesRes.value)
                ? categoriesRes.value
                : [],
        );
        const tree =
            assetTreeRes.status === 'fulfilled' && Array.isArray(assetTreeRes.value)
                ? assetTreeRes.value
                : [];
        setAssets(flattenAssets(tree));
        setAssetLogs(
            recordsOf(assetLogsRes.status === 'fulfilled' ? assetLogsRes.value : null),
        );

        if (failed.length) {
            const detail = results
                .filter(result => result.status === 'rejected')
                .map(result => result.reason?.message)
                .filter(Boolean)[0];
            setError(
                `${failed.join('、')}加载失败${detail ? `：${detail}` : '，请稍后下拉刷新重试'}`,
            );
        }

        if (isRefresh) {
            setRefreshing(false);
        } else {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        fetchAll();
    }, [fetchAll]);

    const summary = useMemo(() => {
        const fundBalance = funds.reduce(
            (total, item) => total + (Number(item.balance) || 0),
            0,
        );
        const assetValue = assets
            .filter(item => item.parentId == null)
            .reduce((total, item) => total + (Number(item.estimatedValue) || 0), 0);
        return {
            fundBalance,
            assetValue,
            fundCount: funds.length,
            assetCount: assets.length,
        };
    }, [funds, assets]);

    const activeFunds = useMemo(
        () => funds.filter(item => item.status === 'ACTIVE'),
        [funds],
    );

    const fundNameById = fundId => {
        const fund = funds.find(item => item.id === fundId);
        return fund ? fund.name : '';
    };

    const openFundAccountModal = () => {
        setModalMode('createFund');
        setFormError('');
        setNotice('');
        setFundAccountForm(createFundAccountForm());
    };

    const openTransactFundModal = () => {
        setModalMode('transactFund');
        setFormError('');
        setNotice('');
        setFundForm({
            ...createFundForm(),
            fundId: activeFunds.length ? activeFunds[0].id : null,
            categoryId: null,
        });
    };

    const openAssetModal = () => {
        setModalMode('createAsset');
        setFormError('');
        setNotice('');
        setAssetForm({
            name: '',
            category: '',
            estimatedValue: '',
            purchasePrice: '',
            remark: '',
        });
    };

    const closeModal = () => {
        if (!submitting) {
            setModalMode(null);
        }
    };

    const handleFundAccountSubmit = async () => {
        setFormError('');
        const name = String(fundAccountForm.name || '').trim();
        if (!name) {
            setFormError('请填写资金名称');
            return;
        }
        const payload = {name};
        const accountName = String(fundAccountForm.accountName || '').trim();
        if (accountName) {
            payload.accountName = accountName;
        }
        const accountNumber = String(fundAccountForm.accountNumber || '').trim();
        if (accountNumber) {
            payload.accountNumber = accountNumber;
        }
        const remark = String(fundAccountForm.remark || '').trim();
        if (remark) {
            payload.remark = remark;
        }

        setSubmitting(true);
        try {
            await propertyApi.createFund(payload);
            setModalMode(null);
            setNotice(`资金账户「${name}」已创建`);
            setTab('fund');
            fetchAll(true);
        } catch (e) {
            setFormError(e?.message || '新建账户失败，请稍后重试');
        } finally {
            setSubmitting(false);
        }
    };

    const handleFundSubmit = async () => {
        setFormError('');
        const fund = activeFunds.find(item => item.id === fundForm.fundId);
        if (!fund) {
            setFormError('请选择可用的资金账户');
            return;
        }
        const amountText = String(fundForm.amount || '').trim();
        const amountNum = Number(amountText);
        if (!amountText || !Number.isFinite(amountNum) || amountNum <= 0) {
            setFormError('请输入大于 0 的金额');
            return;
        }
        const payload = {
            action: fundForm.direction,
            amount: Math.round(amountNum * 100) / 100,
        };
        if (fundForm.categoryId != null) {
            payload.categoryId = fundForm.categoryId;
        }
        const remark = String(fundForm.remark || '').trim();
        if (remark) {
            payload.remark = remark;
        }

        setSubmitting(true);
        try {
            await propertyApi.transactFund(fund.id, payload);
            setModalMode(null);
            setNotice(
                `资金记账成功：${fund.name} ${fundForm.direction === 'INCREASE' ? '增加' : '扣减'} ¥${formatMoney(payload.amount)}`,
            );
            setTab('fund');
            fetchAll(true);
        } catch (e) {
            setFormError(e?.message || '资金记账失败，请稍后重试');
        } finally {
            setSubmitting(false);
        }
    };

    const handleAssetSubmit = async () => {
        setFormError('');
        const name = String(assetForm.name || '').trim();
        if (!name) {
            setFormError('请填写资产名称');
            return;
        }
        const estimatedText = String(assetForm.estimatedValue || '').trim();
        const estimatedNum = Number(estimatedText);
        if (!estimatedText || !Number.isFinite(estimatedNum) || estimatedNum < 0) {
            setFormError('请填写不小于 0 的预估价值');
            return;
        }
        const payload = {
            name,
            estimatedValue: Math.round(estimatedNum * 100) / 100,
        };
        const category = String(assetForm.category || '').trim();
        if (category) {
            payload.category = category;
        }
        const remark = String(assetForm.remark || '').trim();
        if (remark) {
            payload.remark = remark;
        }
        const priceText = String(assetForm.purchasePrice || '').trim();
        if (priceText) {
            const priceNum = Number(priceText);
            if (!Number.isFinite(priceNum) || priceNum < 0) {
                setFormError('购入价不能小于 0');
                return;
            }
            payload.purchasePrice = Math.round(priceNum * 100) / 100;
        }

        setSubmitting(true);
        try {
            await propertyApi.createAsset(payload);
            setModalMode(null);
            setNotice(`资产「${name}」已创建`);
            setTab('asset');
            fetchAll(true);
        } catch (e) {
            setFormError(e?.message || '新建资产失败，请稍后重试');
        } finally {
            setSubmitting(false);
        }
    };

    const renderFundLog = item => {
        const meta = FUND_ACTIONS[item.action] || {
            label: item.action || '流水',
            color: '#64748b',
            bg: '#f1f5f9',
            icon: '•',
        };
        const isIncrease = item.action === 'INCREASE';
        const isDecrease = item.action === 'DECREASE';
        const amountText = isIncrease
            ? `+¥${formatMoney(item.amount)}`
            : isDecrease
              ? `-¥${formatMoney(item.amount)}`
              : meta.label;
        const fundName = item.fundName || fundNameById(item.fundId) || '资金账户';
        return (
            <View key={`fund-log-${item.id}`} style={styles.recordCard}>
                <View style={[styles.recordIconBox, {backgroundColor: meta.bg}]}>
                    <Text style={[styles.recordIconText, {color: meta.color}]}>{meta.icon}</Text>
                </View>
                <View style={styles.recordBody}>
                    <Text style={styles.recordTitle} numberOfLines={1}>
                        {fundName}
                        {item.category ? ` · ${item.category}` : ''}
                    </Text>
                    <Text style={styles.recordMeta} numberOfLines={2}>
                        {formatDateTime(item.occurredAt || item.createdAt)}
                        {item.remark ? ` · ${item.remark}` : ''}
                    </Text>
                </View>
                <Text style={[styles.recordAmount, {color: meta.color}]} numberOfLines={1}>
                    {amountText}
                </Text>
            </View>
        );
    };

    return (
        <View style={styles.container}>
            <ScrollView
                style={styles.scroll}
                contentContainerStyle={styles.content}
                showsVerticalScrollIndicator={false}
                refreshControl={
                    <RefreshControl
                        refreshing={refreshing}
                        onRefresh={() => fetchAll(true)}
                        title="正在刷新"
                    />
                }
            >
                {/* 资金与资产总览 */}
                <View style={styles.overviewRow}>
                    <View style={styles.overviewCard}>
                        <Text style={styles.overviewLabel}>资金余额合计（元）</Text>
                        <Text style={styles.overviewValue}>
                            ¥{formatMoney(summary.fundBalance)}
                        </Text>
                        <Text style={styles.overviewSub}>{summary.fundCount} 个资金账户</Text>
                    </View>
                    <View style={styles.overviewCard}>
                        <Text style={styles.overviewLabel}>资产估值合计（元）</Text>
                        <Text style={[styles.overviewValue, {color: '#0891b2'}]}>
                            ¥{formatMoney(summary.assetValue)}
                        </Text>
                        <Text style={styles.overviewSub}>{summary.assetCount} 项资产</Text>
                    </View>
                </View>

                <View style={styles.segment}>
                    <TouchableOpacity
                        style={[styles.segmentItem, tab === 'fund' && styles.segmentItemActive]}
                        onPress={() => setTab('fund')}
                        activeOpacity={0.8}
                    >
                        <Text
                            style={[styles.segmentText, tab === 'fund' && styles.segmentTextActive]}
                        >
                            资金 {funds.length ? `(${funds.length})` : ''}
                        </Text>
                    </TouchableOpacity>
                    <TouchableOpacity
                        style={[styles.segmentItem, tab === 'asset' && styles.segmentItemActive]}
                        onPress={() => setTab('asset')}
                        activeOpacity={0.8}
                    >
                        <Text
                            style={[styles.segmentText, tab === 'asset' && styles.segmentTextActive]}
                        >
                            资产 {assets.length ? `(${assets.length})` : ''}
                        </Text>
                    </TouchableOpacity>
                </View>

                {notice ? (
                    <View style={styles.noticeBox}>
                        <Text style={styles.noticeText}>{notice}</Text>
                    </View>
                ) : null}
                {error ? (
                    <View style={styles.errorBox}>
                        <Text style={styles.errorText}>{error}</Text>
                    </View>
                ) : null}

                <TouchableOpacity
                    style={styles.addButton}
                    onPress={tab === 'fund' ? openFundAccountModal : openAssetModal}
                    activeOpacity={0.85}
                >
                    <Text style={styles.addButtonText}>
                        {tab === 'fund' ? '＋ 新建账户' : '＋ 新建资产'}
                    </Text>
                </TouchableOpacity>

                {loading ? (
                    <View style={styles.loadingBox}>
                        <ActivityIndicator color="#4f6ef7" />
                        <Text style={styles.loadingText}>正在加载财账数据…</Text>
                    </View>
                ) : tab === 'fund' ? (
                    <>
                        <TouchableOpacity
                            style={styles.collapsibleHeader}
                            onPress={() => setFundsExpanded(prev => !prev)}
                            activeOpacity={0.75}
                        >
                            <Text style={styles.collapsibleTitle}>
                                资金账户（{funds.length}）
                            </Text>
                            <Text style={styles.collapsibleToggle}>
                                {fundsExpanded ? '收起 ▲' : '展开 ▼'}
                            </Text>
                        </TouchableOpacity>
                        {!fundsExpanded ? null : funds.length === 0 ? (
                            <View style={styles.emptyInline}>
                                <Text style={styles.emptyInlineText}>暂无资金账户</Text>
                            </View>
                        ) : (
                            funds.map(fund => {
                                const active = fund.status === 'ACTIVE';
                                return (
                                    <View key={`fund-${fund.id}`} style={styles.recordCard}>
                                        <View
                                            style={[
                                                styles.recordIconBox,
                                                {backgroundColor: '#eef2ff'},
                                            ]}
                                        >
                                            <Text style={styles.recordIcon}>💳</Text>
                                        </View>
                                        <View style={styles.recordBody}>
                                            <Text style={styles.recordTitle} numberOfLines={1}>
                                                {fund.name || '资金账户'}
                                            </Text>
                                            <Text style={styles.recordMeta} numberOfLines={2}>
                                                {fund.accountName || '未登记账户名'}
                                                {fund.remark ? ` · ${fund.remark}` : ''}
                                            </Text>
                                        </View>
                                        <View style={styles.accountRight}>
                                            <Text style={styles.accountBalance}>
                                                ¥{formatMoney(fund.balance)}
                                            </Text>
                                            <View
                                                style={[
                                                    styles.badge,
                                                    {
                                                        backgroundColor: active
                                                            ? '#ecfdf5'
                                                            : '#f1f5f9',
                                                    },
                                                ]}
                                            >
                                                <Text
                                                    style={[
                                                        styles.badgeText,
                                                        {
                                                            color: active
                                                                ? '#059669'
                                                                : '#64748b',
                                                        },
                                                    ]}
                                                >
                                                    {FUND_STATUS[fund.status] ||
                                                        fund.status ||
                                                        '正常'}
                                                </Text>
                                            </View>
                                        </View>
                                    </View>
                                );
                            })
                        )}

                        <TouchableOpacity
                            style={styles.collapsibleHeader}
                            onPress={() => setFundLogsExpanded(prev => !prev)}
                            activeOpacity={0.75}
                        >
                            <Text style={styles.collapsibleTitle}>
                                资金流水（{fundLogs.length}）
                            </Text>
                            <Text style={styles.collapsibleToggle}>
                                {fundLogsExpanded ? '收起 ▲' : '展开 ▼'}
                            </Text>
                        </TouchableOpacity>
                        {!fundLogsExpanded ? null : fundLogs.length === 0 ? (
                            <View style={styles.emptyBox}>
                                <Text style={styles.emptyIcon}>📒</Text>
                                <Text style={styles.emptyTitle}>暂无资金流水</Text>
                                <Text style={styles.emptyDesc}>
                                    点击右下角「记账」对资金账户进行增加或扣减
                                </Text>
                            </View>
                        ) : (
                            fundLogs.map(renderFundLog)
                        )}
                    </>
                ) : (
                    <>
                        <Text style={styles.sectionTitle}>资产清单</Text>
                        {assets.length === 0 ? (
                            <View style={styles.emptyInline}>
                                <Text style={styles.emptyInlineText}>暂无资产</Text>
                            </View>
                        ) : (
                            assets.map(asset => (
                                <View
                                    key={`asset-${asset.id}`}
                                    style={[
                                        styles.recordCard,
                                        asset.depth > 0 && {
                                            marginLeft: Math.min(asset.depth, 3) * 12,
                                        },
                                    ]}
                                >
                                    <View
                                        style={[
                                            styles.recordIconBox,
                                            {backgroundColor: '#ecfeff'},
                                        ]}
                                    >
                                        <Text style={styles.recordIcon}>🏷️</Text>
                                    </View>
                                    <View style={styles.recordBody}>
                                        <Text style={styles.recordTitle} numberOfLines={1}>
                                            {asset.depth > 0 ? '└ ' : ''}
                                            {asset.name || '资产'}
                                        </Text>
                                        <Text style={styles.recordMeta} numberOfLines={1}>
                                            {asset.category || '未分类'} ·{' '}
                                            {ASSET_STATUS[asset.status] ||
                                                asset.status ||
                                                '正常'}
                                        </Text>
                                    </View>
                                    <Text style={styles.assetValue}>
                                        ¥{formatMoney(asset.estimatedValue)}
                                    </Text>
                                </View>
                            ))
                        )}

                        <Text style={styles.sectionTitle}>资产流水</Text>
                        {assetLogs.length === 0 ? (
                            <View style={styles.emptyBox}>
                                <Text style={styles.emptyIcon}>🧾</Text>
                                <Text style={styles.emptyTitle}>暂无资产流水</Text>
                                <Text style={styles.emptyDesc}>
                                    点击「新建资产」登记资产并生成资产流水
                                </Text>
                            </View>
                        ) : (
                            assetLogs.map(item => (
                                <View key={`asset-log-${item.id}`} style={styles.recordCard}>
                                    <View
                                        style={[
                                            styles.recordIconBox,
                                            {backgroundColor: '#ecfeff'},
                                        ]}
                                    >
                                        <Text style={styles.recordIcon}>🧾</Text>
                                    </View>
                                    <View style={styles.recordBody}>
                                        <Text style={styles.recordTitle} numberOfLines={1}>
                                            {item.assetName || '资产'} ·{' '}
                                            {ASSET_ACTIONS[item.action] ||
                                                item.action ||
                                                '记录'}
                                        </Text>
                                        <Text style={styles.recordMeta} numberOfLines={2}>
                                            {formatDateTime(item.createdAt)}
                                            {item.operatorUsername
                                                ? ` · ${item.operatorUsername}`
                                                : ''}
                                            {item.remark ? ` · ${item.remark}` : ''}
                                        </Text>
                                    </View>
                                    {item.valueAfter != null ? (
                                        <Text style={styles.assetValue}>
                                            ¥{formatMoney(item.valueAfter)}
                                        </Text>
                                    ) : null}
                                </View>
                            ))
                        )}
                    </>
                )}

                <Text style={styles.footerTip}>数据来自 java-custom 财产管理接口 · 下拉刷新</Text>
            </ScrollView>

            {/* 右下角浮动记账按钮 */}
            <TouchableOpacity
                style={styles.recordButton}
                onPress={openTransactFundModal}
                activeOpacity={0.85}
                accessibilityLabel="记账"
            >
                <Text style={styles.recordButtonText}>记账</Text>
            </TouchableOpacity>

            {/* 弹窗：新建账户 / 新建资产 / 资金记账 */}
            <Modal
                visible={modalMode != null}
                transparent
                animationType="fade"
                onRequestClose={closeModal}
            >
                <View style={styles.modalMask}>
                    <View style={styles.modalCard}>
                        <ScrollView
                            keyboardShouldPersistTaps="handled"
                            showsVerticalScrollIndicator={false}
                        >
                            <Text style={styles.modalTitle}>
                                {modalMode === 'createFund'
                                    ? '新建账户'
                                    : modalMode === 'transactFund'
                                      ? '资金记账'
                                      : '新建资产'}
                            </Text>
                            <Text style={styles.modalSubtitle}>
                                {modalMode === 'createFund'
                                    ? '创建资金账户，初始余额为 0'
                                    : modalMode === 'transactFund'
                                      ? '对资金账户进行增加或扣减，并记录资金流水'
                                      : '登记一项资产，并生成资产操作流水'}
                            </Text>

                            {modalMode === 'createFund' ? (
                                <>
                                    <Text style={styles.fieldLabel}>资金名称</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundAccountForm.name}
                                        onChangeText={value =>
                                            setFundAccountForm(prev => ({
                                                ...prev,
                                                name: value,
                                            }))
                                        }
                                        placeholder="请输入资金名称"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={128}
                                    />

                                    <Text style={styles.fieldLabel}>账户名称（可选）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundAccountForm.accountName}
                                        onChangeText={value =>
                                            setFundAccountForm(prev => ({
                                                ...prev,
                                                accountName: value,
                                            }))
                                        }
                                        placeholder="例如：工商银行基本户"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={128}
                                    />

                                    <Text style={styles.fieldLabel}>账户号码（可选）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundAccountForm.accountNumber}
                                        onChangeText={value =>
                                            setFundAccountForm(prev => ({
                                                ...prev,
                                                accountNumber: value,
                                            }))
                                        }
                                        placeholder="请输入账户号码"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={128}
                                    />

                                    <Text style={styles.fieldLabel}>备注</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundAccountForm.remark}
                                        onChangeText={value =>
                                            setFundAccountForm(prev => ({
                                                ...prev,
                                                remark: value,
                                            }))
                                        }
                                        placeholder="可填写账户说明"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={500}
                                    />
                                </>
                            ) : modalMode === 'transactFund' ? (
                                <>
                                    <Text style={styles.fieldLabel}>资金账户</Text>
                                    {activeFunds.length === 0 ? (
                                        <Text style={styles.modalHint}>
                                            暂无可用资金账户，请先点击「新建账户」创建
                                        </Text>
                                    ) : (
                                        <View style={styles.chipRow}>
                                            {activeFunds.map(fund => {
                                                const active = fundForm.fundId === fund.id;
                                                return (
                                                    <TouchableOpacity
                                                        key={fund.id}
                                                        style={[
                                                            styles.chip,
                                                            active && styles.chipActive,
                                                        ]}
                                                        onPress={() =>
                                                            setFundForm(prev => ({
                                                                ...prev,
                                                                fundId: fund.id,
                                                            }))
                                                        }
                                                        activeOpacity={0.8}
                                                    >
                                                        <Text
                                                            style={[
                                                                styles.chipText,
                                                                active &&
                                                                    styles.chipTextActive,
                                                            ]}
                                                        >
                                                            {fund.name}
                                                        </Text>
                                                    </TouchableOpacity>
                                                );
                                            })}
                                        </View>
                                    )}

                                    <Text style={styles.fieldLabel}>收支方向</Text>
                                    <View style={styles.kindRow}>
                                        <TouchableOpacity
                                            style={[
                                                styles.kindChip,
                                                fundForm.direction === 'INCREASE' &&
                                                    styles.kindChipIncomeActive,
                                            ]}
                                            onPress={() =>
                                                setFundForm(prev => ({
                                                    ...prev,
                                                    direction: 'INCREASE',
                                                }))
                                            }
                                            activeOpacity={0.8}
                                        >
                                            <Text
                                                style={[
                                                    styles.kindChipText,
                                                    fundForm.direction === 'INCREASE' &&
                                                        styles.kindChipTextActive,
                                                ]}
                                            >
                                                增加
                                            </Text>
                                        </TouchableOpacity>
                                        <TouchableOpacity
                                            style={[
                                                styles.kindChip,
                                                fundForm.direction === 'DECREASE' &&
                                                    styles.kindChipExpenseActive,
                                            ]}
                                            onPress={() =>
                                                setFundForm(prev => ({
                                                    ...prev,
                                                    direction: 'DECREASE',
                                                }))
                                            }
                                            activeOpacity={0.8}
                                        >
                                            <Text
                                                style={[
                                                    styles.kindChipText,
                                                    fundForm.direction === 'DECREASE' &&
                                                        styles.kindChipTextActive,
                                                ]}
                                            >
                                                扣减
                                            </Text>
                                        </TouchableOpacity>
                                    </View>

                                    <Text style={styles.fieldLabel}>金额（元）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundForm.amount}
                                        onChangeText={value =>
                                            setFundForm(prev => ({...prev, amount: value}))
                                        }
                                        placeholder="0.00"
                                        placeholderTextColor="#94a3b8"
                                        keyboardType="numeric"
                                    />

                                    <Text style={styles.fieldLabel}>分类（可选）</Text>
                                    {categories.length === 0 ? (
                                        <Text style={styles.modalHint}>暂无启用中的资金分类</Text>
                                    ) : (
                                        <View style={styles.chipRow}>
                                            <TouchableOpacity
                                                style={[
                                                    styles.chip,
                                                    fundForm.categoryId == null &&
                                                        styles.chipActive,
                                                ]}
                                                onPress={() =>
                                                    setFundForm(prev => ({
                                                        ...prev,
                                                        categoryId: null,
                                                    }))
                                                }
                                                activeOpacity={0.8}
                                            >
                                                <Text
                                                    style={[
                                                        styles.chipText,
                                                        fundForm.categoryId == null &&
                                                            styles.chipTextActive,
                                                    ]}
                                                >
                                                    不指定
                                                </Text>
                                            </TouchableOpacity>
                                            {categories.map(item => {
                                                const active =
                                                    fundForm.categoryId === item.id;
                                                return (
                                                    <TouchableOpacity
                                                        key={item.id}
                                                        style={[
                                                            styles.chip,
                                                            active && styles.chipActive,
                                                        ]}
                                                        onPress={() =>
                                                            setFundForm(prev => ({
                                                                ...prev,
                                                                categoryId: item.id,
                                                            }))
                                                        }
                                                        activeOpacity={0.8}
                                                    >
                                                        <Text
                                                            style={[
                                                                styles.chipText,
                                                                active &&
                                                                    styles.chipTextActive,
                                                            ]}
                                                        >
                                                            {item.name}
                                                        </Text>
                                                    </TouchableOpacity>
                                                );
                                            })}
                                        </View>
                                    )}

                                    <Text style={styles.fieldLabel}>备注</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={fundForm.remark}
                                        onChangeText={value =>
                                            setFundForm(prev => ({...prev, remark: value}))
                                        }
                                        placeholder="可填写用途说明"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={500}
                                    />
                                </>
                            ) : (
                                <>
                                    <Text style={styles.fieldLabel}>资产名称</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={assetForm.name}
                                        onChangeText={value =>
                                            setAssetForm(prev => ({...prev, name: value}))
                                        }
                                        placeholder="请输入资产名称"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={128}
                                    />

                                    <Text style={styles.fieldLabel}>资产分类（可选）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={assetForm.category}
                                        onChangeText={value =>
                                            setAssetForm(prev => ({...prev, category: value}))
                                        }
                                        placeholder="如：办公设备、车辆"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={100}
                                    />

                                    <Text style={styles.fieldLabel}>预估价值（元）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={assetForm.estimatedValue}
                                        onChangeText={value =>
                                            setAssetForm(prev => ({
                                                ...prev,
                                                estimatedValue: value,
                                            }))
                                        }
                                        placeholder="0.00"
                                        placeholderTextColor="#94a3b8"
                                        keyboardType="numeric"
                                    />

                                    <Text style={styles.fieldLabel}>购入价（元，可选）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={assetForm.purchasePrice}
                                        onChangeText={value =>
                                            setAssetForm(prev => ({
                                                ...prev,
                                                purchasePrice: value,
                                            }))
                                        }
                                        placeholder="0.00"
                                        placeholderTextColor="#94a3b8"
                                        keyboardType="numeric"
                                    />

                                    <Text style={styles.fieldLabel}>备注</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={assetForm.remark}
                                        onChangeText={value =>
                                            setAssetForm(prev => ({...prev, remark: value}))
                                        }
                                        placeholder="可填写资产说明"
                                        placeholderTextColor="#94a3b8"
                                        maxLength={500}
                                    />
                                </>
                            )}

                            {formError ? (
                                <View style={[styles.errorBox, {marginTop: 12, marginBottom: 0}]}>
                                    <Text style={styles.errorText}>{formError}</Text>
                                </View>
                            ) : null}

                            <View style={styles.modalActionRow}>
                                <TouchableOpacity
                                    style={[styles.modalButton, styles.modalCancel]}
                                    onPress={closeModal}
                                    disabled={submitting}
                                    activeOpacity={0.8}
                                >
                                    <Text style={styles.modalCancelText}>取消</Text>
                                </TouchableOpacity>
                                <TouchableOpacity
                                    style={[
                                        styles.modalButton,
                                        styles.modalConfirm,
                                        submitting && {opacity: 0.65},
                                    ]}
                                    onPress={
                                        modalMode === 'createFund'
                                            ? handleFundAccountSubmit
                                            : modalMode === 'transactFund'
                                              ? handleFundSubmit
                                              : handleAssetSubmit
                                    }
                                    disabled={
                                        submitting ||
                                        (modalMode === 'transactFund' &&
                                            activeFunds.length === 0)
                                    }
                                    activeOpacity={0.85}
                                >
                                    {submitting ? (
                                        <ActivityIndicator size="small" color="#ffffff" />
                                    ) : (
                                        <Text style={styles.modalConfirmText}>
                                            {modalMode === 'transactFund'
                                                ? '保存记账'
                                                : modalMode === 'createFund'
                                                  ? '创建账户'
                                                  : '创建资产'}
                                        </Text>
                                    )}
                                </TouchableOpacity>
                            </View>
                        </ScrollView>
                    </View>
                </View>
            </Modal>
        </View>
    );
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: '#f4f6fb',
    },
    scroll: {
        flex: 1,
    },
    content: {
        paddingHorizontal: 12,
        paddingTop: 10,
        paddingBottom: 96,
    },
    recordButton: {
        position: 'absolute',
        right: 18,
        bottom: 22,
        width: 54,
        height: 54,
        borderRadius: 27,
        backgroundColor: '#4f6ef7',
        justifyContent: 'center',
        alignItems: 'center',
        shadowColor: '#4f6ef7',
        shadowOffset: {width: 0, height: 6},
        shadowOpacity: 0.32,
        shadowRadius: 9,
        elevation: 6,
        zIndex: 10,
    },
    recordButtonText: {
        fontSize: 13,
        fontWeight: '800',
        color: '#ffffff',
    },
    overviewRow: {
        flexDirection: 'row',
        marginBottom: 10,
    },
    overviewCard: {
        flex: 1,
        backgroundColor: '#ffffff',
        borderRadius: 12,
        padding: 10,
        marginHorizontal: 3,
        borderWidth: 1,
        borderColor: '#e9ecf3',
    },
    overviewLabel: {
        fontSize: 10.5,
        color: '#64748b',
    },
    overviewValue: {
        marginTop: 5,
        fontSize: 16,
        fontWeight: '800',
        color: '#4f6ef7',
    },
    overviewSub: {
        marginTop: 3,
        fontSize: 10.5,
        color: '#94a3b8',
    },
    segment: {
        flexDirection: 'row',
        backgroundColor: '#e8ecf7',
        borderRadius: 10,
        padding: 3,
        marginBottom: 10,
    },
    segmentItem: {
        flex: 1,
        height: 32,
        borderRadius: 8,
        justifyContent: 'center',
        alignItems: 'center',
    },
    segmentItemActive: {
        backgroundColor: '#ffffff',
        shadowColor: '#0f172a',
        shadowOffset: {width: 0, height: 2},
        shadowOpacity: 0.08,
        shadowRadius: 6,
        elevation: 2,
    },
    segmentText: {
        fontSize: 12.5,
        fontWeight: '600',
        color: '#64748b',
    },
    segmentTextActive: {
        color: '#4f6ef7',
    },
    noticeBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: '#ecfdf5',
        borderWidth: 1,
        borderColor: '#a7f3d0',
    },
    noticeText: {
        fontSize: 12,
        color: '#047857',
    },
    errorBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: '#fef2f2',
        borderWidth: 1,
        borderColor: '#fecaca',
    },
    errorText: {
        fontSize: 12,
        color: '#dc2626',
    },
    addButton: {
        height: 36,
        borderRadius: 10,
        backgroundColor: '#4f6ef7',
        justifyContent: 'center',
        alignItems: 'center',
        marginBottom: 10,
        shadowColor: '#4f6ef7',
        shadowOffset: {width: 0, height: 4},
        shadowOpacity: 0.22,
        shadowRadius: 8,
        elevation: 3,
    },
    addButtonText: {
        fontSize: 13.5,
        fontWeight: '700',
        color: '#ffffff',
    },
    loadingBox: {
        paddingVertical: 30,
        alignItems: 'center',
        backgroundColor: '#ffffff',
        borderRadius: 12,
        borderWidth: 1,
        borderColor: '#e9ecf3',
    },
    loadingText: {
        marginTop: 8,
        fontSize: 12,
        color: '#64748b',
    },
    sectionTitle: {
        marginTop: 2,
        marginBottom: 7,
        paddingHorizontal: 2,
        fontSize: 13.5,
        fontWeight: '700',
        color: '#0f172a',
    },
    collapsibleHeader: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        marginTop: 2,
        marginBottom: 7,
        paddingHorizontal: 2,
        paddingVertical: 2,
    },
    collapsibleTitle: {
        fontSize: 13.5,
        fontWeight: '700',
        color: '#0f172a',
    },
    collapsibleToggle: {
        fontSize: 11.5,
        fontWeight: '600',
        color: '#4f6ef7',
    },
    recordCard: {
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: '#ffffff',
        borderRadius: 12,
        padding: 9,
        marginBottom: 7,
        borderWidth: 1,
        borderColor: '#e9ecf3',
    },
    recordIconBox: {
        width: 34,
        height: 34,
        borderRadius: 9,
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 9,
    },
    recordIcon: {
        fontSize: 15,
    },
    recordIconText: {
        fontSize: 17,
        fontWeight: '800',
    },
    recordBody: {
        flex: 1,
    },
    recordTitle: {
        fontSize: 13.5,
        fontWeight: '700',
        color: '#0f172a',
    },
    recordMeta: {
        marginTop: 3,
        fontSize: 11,
        color: '#64748b',
        lineHeight: 15,
    },
    recordAmount: {
        marginLeft: 8,
        fontSize: 13,
        fontWeight: '800',
    },
    accountRight: {
        marginLeft: 8,
        alignItems: 'flex-end',
    },
    accountBalance: {
        fontSize: 13,
        fontWeight: '800',
        color: '#4f6ef7',
    },
    badge: {
        marginTop: 3,
        paddingHorizontal: 7,
        paddingVertical: 2,
        borderRadius: 999,
    },
    badgeText: {
        fontSize: 10,
        fontWeight: '700',
    },
    assetValue: {
        marginLeft: 8,
        fontSize: 12.5,
        fontWeight: '700',
        color: '#0f172a',
    },
    emptyInline: {
        paddingVertical: 12,
        borderRadius: 12,
        backgroundColor: '#ffffff',
        borderWidth: 1,
        borderColor: '#e9ecf3',
        alignItems: 'center',
        marginBottom: 10,
    },
    emptyInlineText: {
        fontSize: 12,
        color: '#94a3b8',
    },
    emptyBox: {
        paddingVertical: 26,
        paddingHorizontal: 16,
        borderRadius: 12,
        backgroundColor: '#ffffff',
        borderWidth: 1,
        borderColor: '#e9ecf3',
        alignItems: 'center',
        marginBottom: 10,
    },
    emptyIcon: {
        fontSize: 26,
    },
    emptyTitle: {
        marginTop: 8,
        fontSize: 14,
        fontWeight: '700',
        color: '#334155',
    },
    emptyDesc: {
        marginTop: 4,
        fontSize: 12,
        color: '#94a3b8',
        textAlign: 'center',
    },
    footerTip: {
        marginTop: 4,
        fontSize: 11,
        color: '#94a3b8',
        textAlign: 'center',
    },
    modalMask: {
        flex: 1,
        backgroundColor: 'rgba(15, 23, 42, 0.45)',
        justifyContent: 'center',
        alignItems: 'center',
        paddingHorizontal: 22,
        paddingVertical: 40,
    },
    modalCard: {
        width: '100%',
        maxWidth: 420,
        maxHeight: '100%',
        backgroundColor: '#ffffff',
        borderRadius: 18,
        padding: 20,
    },
    modalTitle: {
        fontSize: 17,
        fontWeight: '700',
        color: '#0f172a',
    },
    modalSubtitle: {
        marginTop: 4,
        fontSize: 12,
        color: '#64748b',
    },
    modalHint: {
        fontSize: 12,
        color: '#94a3b8',
        lineHeight: 18,
    },
    fieldLabel: {
        marginTop: 14,
        marginBottom: 6,
        fontSize: 12.5,
        fontWeight: '600',
        color: '#334155',
    },
    kindRow: {
        flexDirection: 'row',
        backgroundColor: '#e8ecf7',
        borderRadius: 11,
        padding: 4,
    },
    kindChip: {
        flex: 1,
        height: 36,
        borderRadius: 8,
        justifyContent: 'center',
        alignItems: 'center',
    },
    kindChipIncomeActive: {
        backgroundColor: '#059669',
    },
    kindChipExpenseActive: {
        backgroundColor: '#dc2626',
    },
    kindChipText: {
        fontSize: 13.5,
        fontWeight: '600',
        color: '#64748b',
    },
    kindChipTextActive: {
        color: '#ffffff',
        fontWeight: '700',
    },
    chipRow: {
        flexDirection: 'row',
        flexWrap: 'wrap',
    },
    chip: {
        paddingHorizontal: 10,
        height: 32,
        borderRadius: 9,
        borderWidth: 1.2,
        borderColor: '#e2e8f0',
        backgroundColor: '#f8fafc',
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 8,
        marginBottom: 8,
    },
    chipActive: {
        borderColor: '#4f6ef7',
        backgroundColor: '#eef2ff',
    },
    chipText: {
        fontSize: 12.5,
        fontWeight: '600',
        color: '#475569',
    },
    chipTextActive: {
        color: '#4f6ef7',
    },
    input: {
        height: 44,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: '#e2e8f0',
        backgroundColor: '#f8fafc',
        paddingHorizontal: 12,
        fontSize: 14,
        color: '#0f172a',
    },
    modalActionRow: {
        flexDirection: 'row',
        marginTop: 20,
        marginBottom: 4,
    },
    modalButton: {
        flex: 1,
        height: 44,
        borderRadius: 11,
        justifyContent: 'center',
        alignItems: 'center',
    },
    modalCancel: {
        backgroundColor: '#f1f5f9',
        marginRight: 10,
    },
    modalConfirm: {
        backgroundColor: '#4f6ef7',
    },
    modalCancelText: {
        fontSize: 14,
        fontWeight: '600',
        color: '#475569',
    },
    modalConfirmText: {
        fontSize: 14,
        fontWeight: '700',
        color: '#ffffff',
    },
});
