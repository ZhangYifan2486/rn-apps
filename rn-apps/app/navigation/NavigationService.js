import {CommonActions} from "@react-navigation/native";

class NavigationService {
    constructor() {
        // 导航示例
        this._navigator = null;
        // 现有路由
        this._currentRoute = null;
    }

    setNavigatorRef = (navigatorRef) => {
        this._navigator = navigatorRef;
    };

    // 导航到某个页面
    navigate = (routeName, params) => {
        if (this._navigator) {
            this._navigator.dispatch(
                CommonActions.navigate({
                    name: routeName,
                    params,
                })
            );
        }
    };

    getCurrentRoute = () => {
        return this._currentRoute;
    };

    setCurrentRoute = (route) => {
        this._currentRoute = route;
    };
}

export default new NavigationService();