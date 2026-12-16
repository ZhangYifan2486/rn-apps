import {USER} from '../type';
import {createReducer} from '../reducerUtils';

const initialState = {
    userInfo: {},
};

const actionHandler = {
    [USER.USER_INFO]: (state, action) => {
        return {
            ...state,
            userInfo: action.res
        }
    },
};

export default createReducer(initialState, actionHandler)
