export const periods = {ONCE: '一次性', WEEKLY: '每周待办', MONTHLY: '每月待办'};

const formatDate = date => {
    const pad = n => String(n).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
};

export const todayText = () => formatDate(new Date());

export function periodRange(type, today) {
    const [year, month, day] = today.split('-').map(Number);
    const date = new Date(year, month - 1, day);
    const monday = day - (date.getDay() + 6) % 7;
    const range = type === 'WEEKLY'
        ? [new Date(year, month - 1, monday), new Date(year, month - 1, monday + 6)]
        : [new Date(year, month - 1, 1), new Date(year, month, 0)];
    return range.map(formatDate);
}

function validDate(value) {
    return /^\d{4}-\d{2}-\d{2}$/.test(value) &&
        formatDate(new Date(value + 'T12:00:00')) === value;
}

export function todoPayload(form, original, today) {
    const title = form.title.trim();
    if (!title) {
        throw new Error('请填写待办标题');
    }
    const [startDate, endDate] = form.repeatType === 'ONCE'
        ? [form.startDate.trim() || null, form.endDate.trim() || null]
        : periodRange(form.repeatType, today);
    if ((startDate && !validDate(startDate)) || (endDate && !validDate(endDate))) {
        throw new Error('请填写有效日期，格式为 YYYY-MM-DD');
    }
    if (startDate && endDate && endDate < startDate) {
        throw new Error('结束日期不能早于开始日期');
    }
    // 编辑接口为全量更新，保留网页端设置的图片和事务，状态由后端沿用。
    return {
        title,
        description: form.description.trim() || null,
        category: form.category.trim() || null,
        repeatType: form.repeatType,
        startDate,
        endDate,
        taskId: original?.taskId ?? null,
        imageUrl: original?.imageUrl ?? null,
    };
}
